/* Chama Delivery — checkout Mercado Pago via Orders API. */
'use strict';
(() => {
  const $ = id => document.getElementById(id);
  const money = n => new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' }).format(Number(n) || 0);
  // Preferência visual: nunca armazena dados de conta, apenas claro/escuro.
  function setTheme(theme) {
    const light = theme === 'light';
    document.documentElement.dataset.theme = light ? 'light' : 'dark';
    const toggle = $('themeToggle');
    toggle.setAttribute('aria-checked', String(light));
    toggle.setAttribute('aria-label', light ? 'Ativar tema escuro' : 'Ativar tema claro');
    toggle.setAttribute('title', light ? 'Mudar para tema escuro' : 'Mudar para tema claro');
    toggle.querySelector('.theme-symbol').textContent = light ? '☾' : '☀';
    document.querySelector('meta[name="theme-color"]')?.setAttribute('content',light ? '#ffffff' : '#000000');
    try { localStorage.setItem('chama.theme.v1', light ? 'light' : 'dark'); } catch (_) {}
  }
  const sessionStore = { get: key => { try { return sessionStorage.getItem(key); } catch { return null; } }, set: (key,value) => { try { sessionStorage.setItem(key,value); } catch {} }, remove: key => { try { sessionStorage.removeItem(key); } catch {} } };
  const safe = value => String(value ?? '').replace(/[&<>"']/g, c => ({ '&':'&amp;', '<':'&lt;', '>':'&gt;', '"':'&quot;', "'":'&#39;' })[c]);
  const normalizarBusca = valor => String(valor ?? '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLocaleLowerCase('pt-BR').trim();
  // Produtos de demonstração: ilustrações e preços FICTÍCIOS. Não representam o estoque da adega.
  const makeDemo = (id,nome,descricao,preco,estoque,categoria,img) => ({id,nome,descricao,preco,estoque,ativo:true,categoria:{nome:categoria},imagemUrl:`assets/img/${img}.svg`});
  const demoProducts = [
    makeDemo(1,'Heineken Long Neck','Garrafa 330ml',7.99,23,'Cervejas','heineken'),
    makeDemo(3,'Skol Long Neck','Garrafa 330ml',5.99,20,'Cervejas','skol'),
    makeDemo(501,'Brahma Duplo Malte','Garrafa 350ml',4.99,14,'Cervejas','brahma'),
    makeDemo(502,'Budweiser Long Neck','Garrafa 330ml',7.99,12,'Cervejas','budweiser'),
    makeDemo(503,'Stella Artois','Garrafa 330ml',8.99,10,'Cervejas','stella'),
    makeDemo(504,'Corona Extra','Garrafa 330ml',8.99,12,'Cervejas','corona'),
    makeDemo(505,'Smirnoff Vodka','Garrafa 998ml',54.90,7,'Destilados','smirnoff'),
    makeDemo(506,'Johnnie Walker Red','Garrafa 750ml',89.90,5,'Destilados','johnnie'),
    makeDemo(507,'Absolut Vodka','Garrafa 750ml',79.90,4,'Destilados','absolut'),
    makeDemo(508,'Red Bull','Lata 250ml',9.90,18,'Energéticos','redbull'),
    makeDemo(509,'Monster Energy','Lata 473ml',11.90,12,'Energéticos','monster'),
    makeDemo(510,'Coca-Cola Original','Garrafa 2 litros',11.90,10,'Refrigerantes','coca'),
    makeDemo(511,'Água Mineral','Garrafa 500ml',2.99,30,'Águas','agua'),
    makeDemo(512,'Guaraná Antarctica','Lata 350ml',4.50,0,'Refrigerantes','guarana'),
    makeDemo(513,'Suco de Uva','Garrafa 1 litro',12.90,7,'Sucos','suco')
  ];
  // A classificação enviada pela API sempre prevalece; categorias legadas têm uma lista segura.
  const categoriasNaoAlcoolicas = new Set(['refrigerantes','refrigerante','sucos','suco','agua','aguas','energeticos','energetico','isotonicos','isotonico','chas','cha','cafes','cafe','gelo']);
  function requiresAdult(p) {
    if (typeof p.restritoMaioridade === 'boolean') return p.restritoMaioridade;
    if (typeof p.alcoolico === 'boolean') return p.alcoolico;
    const categoria = String(p.categoria?.nome || '').normalize('NFD').replace(/[\u0300-\u036f]/g,'').trim().toLowerCase();
    return !categoriasNaoAlcoolicas.has(categoria);
  }
  const isMinor = () => state.ageStatus?.dataNascimentoInformada === true && !state.ageStatus.maioridadeConfirmada;
  function applyAgeRestrictions() {
    if (isMinor()) {
      let removed = false;
      Object.keys(state.cart).forEach(id => { if (requiresAdult(getProduct(id)||{})) {delete state.cart[id]; removed=true;} });
      if (removed) {saveCart();toast('Itens com álcool foram removidos do carrinho: sua conta é menor de 18 anos.');}
    }
    renderCategories();renderProducts();renderCart();
  }
  async function refreshAgeStatus() {
    if (!state.auth || state.demo) {state.ageStatus=null;applyAgeRestrictions();return;}
    const loginDaConsulta = state.auth.token;
    let resultado = null;
    try { resultado = await jsonFetch('/usuarios/maioridade',{headers:authorized()}); }
    catch { /* Conta atual pode continuar sem a confirmação de idade. */ }
    if (state.auth?.token !== loginDaConsulta) return;
    state.ageStatus=resultado;
    applyAgeRestrictions();
  }
  const categoryIcon = {'Todas':'▦','Cervejas':'♧','Destilados':'◧','Vinhos':'♢','Energéticos':'ϟ','Refrigerantes':'▣','Combos':'▤','Águas':'◈','Sucos':'◈'};
  const state = {
    products: [], demo: true, category: 'Todas', search: '',
    checkoutToken:null, pixSandbox:false, mpEnabled:false, mpPixEnabled:false, mpSandbox:false, checkoutEnabled:true, pixPedidoId:null, mpPixPedidoId:null, pixCpfTemp:null, cart: {}, auth: null, ageStatus: null, authMode: 'login', pendingCheckout: false, pendingAddress: false, addresses: [], selectedAddressId: null, quote: null
  };
  // Carrinho é persistido no navegador; credenciais e JWT nunca vão para localStorage.
  try { state.cart = JSON.parse(localStorage.getItem('chama.cart.v1') || '{}') || {}; } catch { state.cart = {}; }
  try { state.auth = JSON.parse(sessionStore.get('chama.auth.v1') || 'null'); } catch { state.auth = null; }
  try { state.favorites = new Set(JSON.parse(localStorage.getItem('chama.favorites.v1') || '[]')); } catch { state.favorites = new Set(); }

  // Não exibir dados da sessão anterior ao trocar de conta no mesmo navegador.
  function limparDadosDeEnderecoDaSessao() {
    state.addresses = [];
    state.selectedAddressId = null;
    state.quote = null;
    state.pendingAddress = false;
    state.pendingCheckout = false;
    state.pixPedidoId=null;state.mpPixPedidoId=null;state.pixCpfTemp=null;
    sessionStore.remove('chama.checkout.v096');
    $('deliveryLocation').textContent = 'Área de entrega a definir';
    $('addressList').textContent = '';
    $('ordersContent').textContent = '';
    $('notificationsContent').textContent = '';
    $('shippingQuote').textContent = 'Selecione um endereço para calcular o frete.';
    $('addressError').textContent = '';
    $('addressForm').reset();
    $('addressDetails').open = false;
    $('addressShortcutStatus').textContent = state.auth
      ? 'Clique em Cadastrar endereço para consultar o valor de entrega.'
      : 'Entre ou cadastre-se para salvar um endereço e consultar o frete.';
    updateQuoteUI();
  }

  let noticeTimer;
  function toast(text) {
    $('notice').textContent = text;
    $('notice').classList.add('show');
    clearTimeout(noticeTimer);
    noticeTimer = setTimeout(() => $('notice').classList.remove('show'), 3300);
  }
  function emoji(product) {
    if(product.combo) return '🎁';
    const name = `${product.nome || ''} ${product.categoria?.nome || ''}`.toLowerCase();
    if (/água|agua/.test(name)) return '💧';
    if (/energ/.test(name)) return '⚡';
    if (/refri|coca|guaraná|guarana|soda/.test(name)) return '🥤';
    if (/suco/.test(name)) return '🧃';
    if (/vinho/.test(name)) return '🍷';
    if (/gelo/.test(name)) return '🧊';
    return '🍺';
  }
  function imageUrl(value) {
    if (!value) return '';
    // Ilustrações locais de demonstração: também funcionam ao abrir o HTML por arquivo.
    if (/^assets\/img\/[a-z0-9-]+\.svg$/i.test(value)) return value;
    try {
      const url = new URL(value, location.href);
      return ['http:', 'https:'].includes(url.protocol) ? safe(url.href) : '';
    } catch { return ''; }
  }
  function saveCart() {
    state.checkoutToken = null;
    sessionStore.remove('chama.checkout.v096');
    try { localStorage.setItem('chama.cart.v1', JSON.stringify(state.cart)); } catch { /* preview continues without persistence */ }
    renderCartCount();
  }
  function getProduct(id) { return state.products.find(p => String(p.id) === String(id)); }
  function visual(p) {
    const image = imageUrl(p.imagemUrl);
    return image ? `<img src="${image}" alt="${safe(p.nome)}" loading="lazy" onerror="this.style.display='none'">` : `<span class="product-emoji" aria-hidden="true">${emoji(p)}</span>`;
  }
  function renderCartCount() {
    const count = Object.values(state.cart).reduce((sum,n)=>sum+(Number(n)||0),0);
    $('cartCount').textContent = count;
    renderSidebar();
  }
  function renderCategories() {
    const cats = [...new Set(state.products.filter(p => !isMinor() || !requiresAdult(p)).map(p => p.categoria?.nome || 'Outros'))];
    if (isMinor() && state.category !== 'Todas' && !cats.includes(state.category)) state.category = 'Todas';
    if (state.category !== 'Todas' && !cats.includes(state.category)) state.category = 'Todas';
    const order = ['Cervejas','Destilados','Vinhos','Energéticos','Refrigerantes','Combos'];
    cats.sort((a,b) => (order.indexOf(a)<0 ? 100 : order.indexOf(a)) - (order.indexOf(b)<0 ? 100 : order.indexOf(b)));
    $('categoryList').innerHTML = ['Todas',...cats].map(c => `<button class="category-btn ${state.category === c ? 'active' : ''}" data-category="${safe(c)}" type="button" aria-pressed="${state.category===c}"><span class="category-icon" aria-hidden="true">${categoryIcon[c]||'◈'}</span>${safe(c)}</button>`).join('');
  }
  function renderProducts() {
    const term = normalizarBusca(state.search);
    const list = state.products.filter(p => (!isMinor() || !requiresAdult(p)) &&
      (state.category === 'Todas' || (p.categoria?.nome || 'Outros') === state.category) &&
      normalizarBusca(`${p.nome} ${p.descricao || ''} ${p.categoria?.nome || ''}`).includes(term));
    $('catalogMessage').textContent = `${list.length} ${list.length===1?'produto':'produtos'}${isMinor() ? ' sem álcool · conta menor de 18 anos' : ''}`;
    $('productGrid').innerHTML = list.length ? list.map(p => {
      const stock = Number(p.estoque) || 0;
      return `<article class="product-card"><div class="product-picture">${visual(p)}<span class="product-tag ${stock<=0?'out':''}">${stock <= 0 ? 'Esgotado' : 'Disponível'}</span><button type="button" class="favorite ${state.favorites.has(String(p.id))?'active':''}" data-favorite="${safe(p.id)}" aria-label="${state.favorites.has(String(p.id))?'Remover dos':'Adicionar aos'} favoritos: ${safe(p.nome)}" title="Favoritar">${state.favorites.has(String(p.id))?'♥':'♡'}</button></div><div class="product-body"><span class="product-category">${safe(p.categoria?.nome || 'Bebidas')}</span><h3>${safe(p.nome)}</h3><p class="product-desc">${safe(p.descricao || '')}</p>${p.combo ? `<p class="combo-products" title="Bebidas incluídas no kit">${(p.comboItens||[]).map(i=>`${safe(i.quantidade)}× ${safe(i.nome)}`).join(' · ')}</p>` : ''}<div class="product-bottom"><span class="product-price">${money(p.preco)}</span><button class="add-btn" type="button" aria-label="Adicionar ${safe(p.nome)} ao carrinho" data-add="${safe(p.id)}" ${stock <= 0 ? 'disabled' : ''}>+</button></div></div></article>`;
    }).join('') : '<div class="empty-products">Nenhuma bebida encontrada. Tente outra busca ou categoria.</div>';
    renderSearchSuggestions();
  }
  // Sugestões locais derivadas do mesmo catálogo da loja (não fazem requisições extras).
  // A lista respeita a classificação etária; produtos sem estoque aparecem como esgotados.
  let sugestoesAtuais = [];
  let sugestaoAtiva = -1;
  function fecharSugestoes() {
    sugestoesAtuais = [];
    sugestaoAtiva = -1;
    $('searchSuggestions').hidden = true;
    $('searchSuggestions').replaceChildren();
    $('searchInput').setAttribute('aria-expanded', 'false');
    $('searchInput').removeAttribute('aria-activedescendant');
  }
  function atualizarSugestaoAtiva() {
    const itens = $('searchSuggestions').querySelectorAll('[data-suggestion-id]');
    itens.forEach((item,indice) => {
      item.classList.toggle('active', indice === sugestaoAtiva);
      item.setAttribute('aria-selected', String(indice === sugestaoAtiva));
    });
    const ativo = itens[sugestaoAtiva];
    if (ativo) {
      $('searchInput').setAttribute('aria-activedescendant', ativo.id);
      ativo.scrollIntoView({block:'nearest'});
    } else $('searchInput').removeAttribute('aria-activedescendant');
  }
  function renderSearchSuggestions() {
    const entrada = $('searchInput');
    const termo = normalizarBusca(state.search);
    if (!termo || document.activeElement !== entrada) { fecharSugestoes(); return; }
    const pontuacao = p => {
      const nome = normalizarBusca(p.nome);
      if (nome.startsWith(termo)) return 0;
      if (nome.includes(termo)) return 1;
      return 2;
    };
    sugestoesAtuais = state.products
      .filter(p => (!isMinor() || !requiresAdult(p)) &&
        normalizarBusca(`${p.nome} ${p.descricao || ''} ${p.categoria?.nome || ''}`).includes(termo))
      .sort((a,b) => pontuacao(a)-pontuacao(b) || Number(b.estoque>0)-Number(a.estoque>0) || String(a.nome).localeCompare(String(b.nome),'pt-BR'))
      .slice(0,6);
    const dropdown = $('searchSuggestions');
    sugestaoAtiva = -1;
    dropdown.innerHTML = sugestoesAtuais.length ? sugestoesAtuais.map((p,indice) => {
      const imagem = imageUrl(p.imagemUrl);
      const thumb = imagem ? `<img src="${imagem}" alt="" loading="lazy" onerror="this.style.display='none'">` : `<span aria-hidden="true">${emoji(p)}</span>`;
      const esgotado = Number(p.estoque) <= 0;
      return `<button id="searchSuggestion${indice}" type="button" class="search-suggestion" role="option" aria-selected="false" data-suggestion-id="${safe(p.id)}">
        <span class="search-suggestion-thumb">${thumb}</span>
        <span class="search-suggestion-info"><strong>${safe(p.nome)}</strong><small>${safe(p.categoria?.nome || 'Bebidas')} · ${esgotado?'Esgotado':'Disponível'}</small></span>
        <span class="search-suggestion-price">${money(p.preco)}</span>
      </button>`;
    }).join('') : '<p class="search-suggestions-empty">Nenhum produto encontrado.</p>';
    dropdown.hidden = false;
    entrada.setAttribute('aria-expanded', 'true');
  }
  function selecionarSugestao(id) {
    const produto = getProduct(id);
    if (!produto || (isMinor() && requiresAdult(produto))) {fecharSugestoes();return;}
    state.category = 'Todas';
    state.search = produto.nome;
    $('searchInput').value = produto.nome;
    renderCategories();
    renderProducts();
    fecharSugestoes();
    $('searchInput').blur();
    document.getElementById('catalogo').scrollIntoView({behavior:'smooth',block:'start'});
  }
  async function jsonFetch(path, options = {}) {
    const controller = new AbortController();
    // Render Free pode levar mais tempo para despertar; não mostrar produtos fictícios durante indisponibilidade.
    const abort = setTimeout(() => controller.abort(), path === '/produtos' ? 65000 : 20000);
    try {
      const res = await fetch(path, { ...options, signal: controller.signal, headers: { 'Accept':'application/json', ...(options.body ? { 'Content-Type':'application/json' } : {}), ...(options.headers || {}) } });
      const type = res.headers.get('content-type') || '';
      const data = type.includes('json') ? await res.json() : null;
      if (!res.ok) {
        const message = data?.detail || data?.message || data?.error || `HTTP ${res.status}`;
        const err = new Error(message);
        err.status = res.status;
        throw err;
      }
      // PATCH de notificacoes responde HTTP 204 (sucesso sem corpo JSON).
      // O servidor ja gravou a leitura; nao tratar a resposta vazia como erro.
      if (res.status === 204 || res.status === 205) return null;
      if (!type.includes('json')) throw new Error('Resposta da API não é JSON');
      return data;
    } finally { clearTimeout(abort); }
  }
  async function loadProducts() {
    $('modeChip').textContent = 'Consultando API...';
    try {
      const products = await jsonFetch('/produtos');
      if (!Array.isArray(products)) throw new Error('Formato inesperado de catálogo');
      state.products = products.filter(p => p.ativo !== false).map(p => ({ ...p, categoria:p.categoria || { nome:'Outros' } }));
      state.demo = false;
      $('modeChip').className = 'mode-chip live';
      $('modeChip').textContent = '● Catálogo conectado ao backend';
    } catch {
      // Demonstração só quando o HTML é aberto diretamente como arquivo.
      // Em localhost/Render, NUNCA fingir estoque/preços reais com itens fictícios.
      state.demo = location.protocol === 'file:';
      state.products = state.demo ? demoProducts : [];
      $('modeChip').className = 'mode-chip demo';
      $('modeChip').textContent = state.demo
        ? '◉ Modo demonstração (sem servidor)'
        : 'Catálogo temporariamente indisponível — tente atualizar';
    }
    // Evita carregar quantidades inválidas vindas de sessões com catálogo diferente.
    Object.keys(state.cart).forEach(id => { const p=getProduct(id); if(!p || p.estoque <= 0) delete state.cart[id]; else state.cart[id] = Math.min(Number(state.cart[id]) || 0, Number(p.estoque)); });
    saveCart();
    applyAgeRestrictions();
    if (state.auth && !state.ageStatus) refreshAgeStatus();
  }
  function addToCart(id) {
    const p = getProduct(id);
    if (!p) return;
    if (isMinor() && requiresAdult(p)) {toast('Bebidas alcoólicas só podem ser compradas por maiores de 18 anos.');return;}
    if (Number(state.cart[id] || 0) >= Number(p.estoque || 0)) { toast('Você atingiu o estoque disponível.'); return; }
    state.cart[id] = (Number(state.cart[id]) || 0) + 1;
    saveCart();
    toast(`${p.nome} adicionado ao carrinho!`);
  }
  function cartLines() { return Object.entries(state.cart).map(([id, quantity]) => ({ p:getProduct(id), quantity:Number(quantity) })).filter(item => item.p && item.quantity > 0); }
  function renderSidebar() {
    const entries = cartLines();
    const count = entries.reduce((sum,{quantity})=>sum+quantity,0);
    const total = entries.reduce((sum,{p,quantity})=>sum+Number(p.preco)*quantity,0);
    $('sidebarCount').textContent = `${count} ${count===1?'item':'itens'}`;
    $('sidebarSubtotal').textContent = money(total);
    $('sidebarTotal').textContent = money(total);
    $('sidebarItems').innerHTML = entries.length ? entries.map(({p,quantity}) => `<div class="sidebar-item"><div>${visual(p)}</div><div class="summary-info"><h3>${safe(p.nome)}</h3><p>${safe(p.descricao||'')}</p><div class="mini-stepper"><button type="button" data-change="${safe(p.id)}" data-delta="-1" aria-label="Diminuir ${safe(p.nome)}">−</button> ${quantity} <button type="button" data-change="${safe(p.id)}" data-delta="1" aria-label="Aumentar ${safe(p.nome)}">+</button></div></div><strong>${money(Number(p.preco)*quantity)}</strong></div>`).join('') : '<div class="sidebar-empty">Seu carrinho está vazio.<br>Escolha sua bebida favorita!</div>';
    $('sidebarCheckout').disabled = !entries.length || (!state.demo && !state.checkoutEnabled);
  }
  function renderCart() {
    const entries = cartLines();
    $('cartItems').innerHTML = entries.length ? entries.map(({p,quantity}) => `<div class="cart-row"><div class="cart-thumb">${visual(p)}</div><div class="cart-row-main"><h3>${safe(p.nome)}</h3><strong>${money(Number(p.preco) * quantity)}</strong><div class="stepper"><button type="button" data-change="${safe(p.id)}" data-delta="-1" aria-label="Diminuir ${safe(p.nome)}">−</button><span>${quantity}</span><button type="button" data-change="${safe(p.id)}" data-delta="1" aria-label="Aumentar ${safe(p.nome)}">+</button><button type="button" class="remove-btn" data-remove="${safe(p.id)}">Remover</button></div></div></div>`).join('') : '<div class="cart-empty"><span>🛒</span>Seu carrinho ainda está vazio.<br>Escolha uma bebida para começar!</div>';
    const total = entries.reduce((sum, {p,quantity}) => sum + Number(p.preco) * quantity, 0);
    $('cartTotal').textContent = money(total);
    $('checkoutBtn').disabled = !entries.length || (!state.demo && !state.checkoutEnabled);
    $('checkoutBtn').textContent = !state.demo && !state.checkoutEnabled
      ? 'Pedidos temporariamente indisponíveis (homologação)'
      : state.demo ? 'Simular pedido →' : 'Escolher endereço e calcular frete →';
  }
  function cartChange(id, delta) {
    const p = getProduct(id); if (!p) return;
    if (isMinor() && requiresAdult(p)) {toast('Produto exclusivo para maiores de 18 anos.');return;}
    const quantity = Math.max(0,Math.min(Number(p.estoque)||0,(Number(state.cart[id])||0)+delta));
    if (quantity) state.cart[id] = quantity; else delete state.cart[id];
    saveCart(); renderCart();
  }
  const overlays = ['cartDrawer','authModal','ordersModal','notificationsModal','addressModal','pixModal','mpPixModal','profileModal'];
  function closeOverlay() {
    overlays.forEach(id => $(id).hidden = true);
    $('backdrop').hidden = true;
    state.pendingCheckout = false;
    state.pendingAddress = false;
    document.body.style.overflow = '';
  }
  function openOverlay(id) {
    overlays.forEach(key => $(key).hidden = key !== id);
    $('backdrop').hidden = false;
    document.body.style.overflow = 'hidden';
    if (id === 'cartDrawer') renderCart();
  }
  function updateAccount() {
    // O acesso administrativo substitui "Pedidos" na barra da loja.
    // CLIENTE e visitante continuam com a consulta de seus pedidos.
    const admin = state.auth?.role === 'ADMIN';
    const navOrders = $('ordersBtn');
    navOrders.querySelector('.nav-label').textContent = admin ? 'Painel ADMIN' : 'Pedidos';
    navOrders.querySelector('.nav-icon').textContent = admin ? '▦' : '☷';
    navOrders.title = admin ? 'Abrir painel administrativo' : 'Meus pedidos';
    navOrders.setAttribute('aria-label', navOrders.title);
    const mobileOrders = $('mobileOrdersBtn');
    mobileOrders.querySelector('span').textContent = admin ? '▦' : '☷';
    mobileOrders.lastChild.textContent = admin ? 'Painel ADMIN' : 'Pedidos';
    mobileOrders.title = navOrders.title;
    mobileOrders.setAttribute('aria-label', navOrders.title);
    $('notificationsBtn').hidden = state.auth?.role !== 'CLIENTE';
    $('mobileNotificationsBtn').hidden = state.auth?.role !== 'CLIENTE';
    $('accountLabel').textContent = state.auth ? state.auth.nome?.split(' ')[0] || 'Conta' : 'Entrar';
    $('accountBtn').title = state.auth ? 'Abrir meu perfil' : 'Entrar na conta';
    if (!state.auth) $('addressShortcutStatus').textContent = 'Entre ou cadastre-se para salvar um endereço e consultar o frete.';
    else if (!state.quote) $('addressShortcutStatus').textContent = 'Clique em Cadastrar endereço para consultar o valor de entrega.';
  }
  // Login feito na loja por um ENTREGADOR deve abrir o painel exclusivo.
  // A tela de motoboy utiliza uma chave de sessão separada da loja.
  function redirecionarEntregador(auth) {
    if (auth?.role !== 'ENTREGADOR' || !auth.token) return false;
    sessionStore.set('chama.entregador.auth.v1', auth.token);
    sessionStore.remove('chama.auth.v1');
    state.auth = null;
    state.ageStatus = null;
    limparDadosDeEnderecoDaSessao();
    state.cart = {};
    saveCart();
    location.replace('/motoboy.html');
    return true;
  }
  // ADMIN usa uma área de gestão, nunca o checkout da loja.
  function redirecionarAdministrador(auth) {
    if (auth?.role !== 'ADMIN' || !auth.token) return false;
    sessionStore.set('chama.admin.auth.v1', auth.token);
    sessionStore.remove('chama.auth.v1');
    state.auth = null;
    state.ageStatus = null;
    limparDadosDeEnderecoDaSessao();
    location.replace('/admin.html');
    return true;
  }
  // Fotos de perfil não são públicas: busca autenticada e URL temporária, somente em memória.
  let fotoPerfilUrl = null;
  function iniciais(nome) {
    const palavras = String(nome || '').trim().split(/\s+/).filter(Boolean);
    return (palavras.length > 1 ? palavras[0][0] + palavras[palavras.length - 1][0] : palavras[0]?.slice(0,2) || '?').toUpperCase();
  }
  function limparFotoPerfil() {
    if (fotoPerfilUrl) URL.revokeObjectURL(fotoPerfilUrl);
    fotoPerfilUrl = null;
    $('profilePhoto').hidden = true;
    $('profilePhoto').removeAttribute('src');
    $('profileInitials').hidden = false;
    $('accountAvatar').hidden = true;
    $('accountAvatar').removeAttribute('src');
    $('accountAvatarFallback').hidden = false;
    $('profileRemovePhoto').hidden = true;
  }
  function exibirDadosDoPerfil(pessoa) {
    $('profileName').textContent = pessoa.nome || 'Cliente';
    $('profileEmail').textContent = pessoa.email || '';
    $('profileNameInput').value = pessoa.nome || '';
    $('profileEmailReadonly').value = pessoa.email || '';
    $('profileInitials').textContent = iniciais(pessoa.nome);
  }
  async function carregarFotoPerfil() {
    if (!state.auth?.token || state.demo) {limparFotoPerfil();return;}
    const token = state.auth.token;
    try {
      const resposta = await fetch('/usuarios/me/foto', {headers:{Authorization:`Bearer ${token}`}, cache:'no-store'});
      if (state.auth?.token !== token) return;
      if (!resposta.ok) { limparFotoPerfil(); return; }
      const blob = await resposta.blob();
      if (state.auth?.token !== token) return;
      if (blob.type !== 'image/png' || blob.size > 1024 * 1024) {limparFotoPerfil();return;}
      limparFotoPerfil();
      fotoPerfilUrl = URL.createObjectURL(blob);
      $('profilePhoto').src = fotoPerfilUrl; $('profilePhoto').hidden = false;
      $('profileInitials').hidden = true;
      $('accountAvatar').src = fotoPerfilUrl; $('accountAvatar').hidden = false;
      $('accountAvatarFallback').hidden = true;
      $('profileRemovePhoto').hidden = false;
    } catch {if (state.auth?.token === token) limparFotoPerfil();}
  }
  async function abrirPerfil() {
    if (!state.auth) {openAuth();return;}
    exibirDadosDoPerfil(state.auth);
    $('profileError').textContent = '';
    $('profilePhotoError').textContent = '';
    $('profilePasswordForm').reset();
    openOverlay('profileModal');
    const token = state.auth.token;
    try {
      const perfil = await jsonFetch('/usuarios/me', {headers:{Authorization:`Bearer ${token}`},cache:'no-store'});
      if (state.auth?.token !== token) return;
      state.auth = {...state.auth, nome:perfil.nome, email:perfil.email};
      sessionStore.set('chama.auth.v1',JSON.stringify(state.auth));
      exibirDadosDoPerfil(perfil);
      updateAccount();
      if (!perfil.fotoDisponivel) limparFotoPerfil();
      else await carregarFotoPerfil();
    } catch(error) {
      if (state.auth?.token === token) $('profileError').textContent = error.status === 401
        ? 'Sessão expirada. Saia e entre novamente.' : 'Não foi possível atualizar os dados: ' + error.message;
    }
  }
  function sairDaConta() {
    resetarAvisos();
    state.auth = null;
    state.ageStatus = null;
    sessionStore.remove('chama.auth.v1');
    limparFotoPerfil();
    limparDadosDeEnderecoDaSessao();
    state.cart = {}; saveCart(); renderCart();
    closeOverlay(); updateAccount(); applyAgeRestrictions();
    $('profilePasswordForm').reset();
    toast('Você saiu da sua conta.');
  }
  async function salvarNomePerfil(evento) {
    evento.preventDefault();
    if (!state.auth) return;
    const token=state.auth.token;
    const btn=$('profileNameSave');btn.disabled=true;$('profileError').textContent='';
    try {
      const perfil=await jsonFetch('/usuarios/me',{method:'PATCH',headers:{Authorization:`Bearer ${token}`},body:JSON.stringify({nome:$('profileNameInput').value.trim()})});
      if (state.auth?.token !== token) return;
      state.auth={...state.auth,nome:perfil.nome};
      sessionStore.set('chama.auth.v1',JSON.stringify(state.auth));
      exibirDadosDoPerfil(state.auth);updateAccount();toast('Nome atualizado!');
    } catch(e) {if (state.auth?.token===token) $('profileError').textContent='Erro ao alterar nome: '+e.message;}
    finally{btn.disabled=false;}
  }
  async function alterarSenhaPerfil(evento) {
    evento.preventDefault();
    if (!state.auth) return;
    const token=state.auth.token, btn=$('profilePasswordSave');btn.disabled=true;$('profileError').textContent='';
    try {
      const res=await fetch('/usuarios/me/senha',{method:'POST',headers:{Authorization:`Bearer ${token}`,'Content-Type':'application/json'},body:JSON.stringify({senhaAtual:$('profileOldPassword').value,novaSenha:$('profileNewPassword').value})});
      if (state.auth?.token !== token) return;
      if (!res.ok) throw new Error(res.status===400?'Confira a senha atual e os requisitos da nova senha.':`HTTP ${res.status}`);
      // V09.4: servidor revoga tokens antigos imediatamente ao trocar a senha.
      sairDaConta();toast('Senha alterada! Entre novamente com a senha nova.');openAuth();
    } catch(e){if (state.auth?.token===token) $('profileError').textContent='Não foi possível alterar a senha: '+e.message;}
    finally{btn.disabled=false;}
  }
  async function enviarFotoPerfil() {
    const arquivo=$('profilePhotoInput').files?.[0];
    if (!arquivo || !state.auth) return;
    $('profilePhotoError').textContent='';
    if (!['image/jpeg','image/png'].includes(arquivo.type) || arquivo.size > 2*1024*1024) {
      $('profilePhotoError').textContent='Escolha JPG ou PNG de até 2 MB.';return;
    }
    const token=state.auth.token, dados=new FormData(); dados.append('foto',arquivo);
    $('profilePhotoInput').disabled=true;
    try {
      const response=await fetch('/usuarios/me/foto',{method:'POST',headers:{Authorization:`Bearer ${token}`},body:dados});
      if (state.auth?.token !== token) return;
      if (!response.ok) throw new Error(`HTTP ${response.status}. Confira a foto escolhida.`);
      await carregarFotoPerfil();toast('Foto de perfil atualizada!');
    } catch(e){if(state.auth?.token===token)$('profilePhotoError').textContent='Falha ao enviar foto: '+e.message;}
    finally{$('profilePhotoInput').disabled=false;$('profilePhotoInput').value='';}
  }
  async function removerFotoPerfil() {
    if (!state.auth || !window.confirm('Remover a foto deste perfil?')) return;
    const token=state.auth.token;
    try {
      const response=await fetch('/usuarios/me/foto',{method:'DELETE',headers:{Authorization:`Bearer ${token}`}});
      if (state.auth?.token !== token) return;
      if (!response.ok) throw new Error(`HTTP ${response.status}`);
      limparFotoPerfil();toast('Foto removida!');
    } catch(e){if(state.auth?.token===token)$('profilePhotoError').textContent='Falha ao remover foto: '+e.message;}
  }

  function setAuthMode(mode) {
    state.authMode = mode;
    $('loginTab').classList.toggle('active', mode === 'login');
    $('signupTab').classList.toggle('active', mode === 'signup');
    $('authRecoverLink').hidden = mode !== 'login';
    $('nameGroup').hidden = mode !== 'signup';
    $('birthGroup').hidden = mode !== 'signup';
    $('birthInput').required = mode === 'signup';
    $('nameInput').required = mode === 'signup';
    $('passwordInput').autocomplete = mode === 'signup' ? 'new-password' : 'current-password';
    $('passwordInput').minLength = mode === 'signup' ? 8 : 1;
    $('authTitle').textContent = mode === 'login' ? 'Bem-vindo de volta!' : 'Chega mais!';
    $('authSubtitle').textContent = mode === 'login' ? 'Entre para acompanhar seus pedidos.' : 'Crie sua conta para começar a pedir.';
    $('authSubmit').textContent = mode === 'login' ? 'Entrar na minha conta →' : 'Criar minha conta →';
    $('authError').textContent = '';
  }
  function openAuth() { setAuthMode('login'); $('authForm').reset(); openOverlay('authModal'); }
  async function handleAuth(e) {
    e.preventDefault();
    if (state.demo) { $('authError').textContent = 'O login real precisa do backend Spring Boot rodando. Use o modo demonstração para explorar o catálogo e simular o carrinho.'; return; }
    const email = $('emailInput').value.trim(); const senha = $('passwordInput').value;
    $('authSubmit').disabled = true; $('authError').textContent = '';
    try {
      if (state.authMode === 'signup') {
        await jsonFetch('/usuarios', { method:'POST', body:JSON.stringify({nome:$('nameInput').value.trim(), email, senha, dataNascimento:$('birthInput').value}) });
      }
      const auth = await jsonFetch('/usuarios/login', { method:'POST', body:JSON.stringify({email,senha}) });
      if (!auth.token) throw new Error('Token ausente na resposta');
      if (redirecionarEntregador(auth)) return;
      if (redirecionarAdministrador(auth)) return;
      const returnToCheckout = state.pendingCheckout;
      const returnToAddress = state.pendingAddress;
      state.auth = auth;
      limparDadosDeEnderecoDaSessao();
      sessionStore.set('chama.auth.v1',JSON.stringify(auth));
      state.ageStatus=null;
      updateAccount(); iniciarAvisos(); closeOverlay(); await refreshAgeStatus(); void carregarFotoPerfil(); toast(`Olá, ${auth.nome || 'cliente'}!`);
      if (returnToCheckout || returnToAddress) await openAddresses();
    } catch (error) {
      $('authError').textContent = error.status === 401 || error.status === 404 ? 'E-mail ou senha inválidos.' : `Não foi possível entrar: ${error.message}`;
    } finally { $('authSubmit').disabled = false; }
  }
  // Notificações pertencem ao usuário autenticado; nenhum dado é armazenado em localStorage.
  let avisosTimer = null;
  let avisosInicializados = false;
  let ultimoAvisoId = 0;
  function resetarAvisos() {
    if (avisosTimer) clearInterval(avisosTimer);
    avisosTimer = null;
    avisosInicializados = false;
    ultimoAvisoId = 0;
    $('notificationsCount').hidden = true;
    $('mobileNotificationsCount').hidden = true;
    $('notificationsContent').textContent = '';
  }
  function iniciarAvisos() {
    resetarAvisos();
    if (state.demo || state.auth?.role !== 'CLIENTE') return;
    void buscarAvisos(false);
    avisosTimer = setInterval(() => {
      if (!document.hidden && state.auth?.role === 'CLIENTE') void buscarAvisos(false);
    }, 20000);
  }
  async function buscarAvisos(exibirLista) {
    if (state.demo || state.auth?.role !== 'CLIENTE') return;
    const token = state.auth.token;
    try {
      const avisos = await jsonFetch('/notificacoes', {headers:{Authorization:`Bearer ${token}`},cache:'no-store'});
      if (state.auth?.token !== token) return;
      const lista = Array.isArray(avisos) ? avisos : [];
      const novos = lista.filter(a => Number(a.id) > ultimoAvisoId);
      ultimoAvisoId = Math.max(ultimoAvisoId,...lista.map(a=>Number(a.id)||0));
      if (avisosInicializados && novos.length) toast(novos[novos.length-1].titulo + ' — veja seus avisos.');
      avisosInicializados = true;
      const qtd=lista.filter(a=>!a.lida).length;
      $('notificationsCount').textContent = qtd > 99 ? '99+' : String(qtd);
      $('notificationsCount').hidden = qtd===0;
      $('mobileNotificationsCount').textContent = qtd > 99 ? '99+' : String(qtd);
      $('mobileNotificationsCount').hidden = qtd===0;
      if (exibirLista || !$('notificationsModal').hidden) {
        $('notificationsContent').innerHTML = lista.length ? lista.map(a => `
          <article class="notification-item ${a.lida?'is-read':''}">
            <strong>${safe(a.titulo)}</strong>
            <p>${safe(a.mensagem)}</p>
            <div class="notification-actions"><time>${safe((a.criadaEm||'').replace('T',' ').slice(0,16))}</time>
            ${a.lida ? '<span>✓ Lida</span>' : `<button type="button" data-ler-aviso="${Number(a.id)}">Marcar como lida</button>`}
            </div>
          </article>`).join('') : '<p class="cart-empty">Você ainda não tem notificações.</p>';
      }
    } catch (error) {
      if (exibirLista && state.auth?.token === token) {
        $('notificationsContent').textContent = 'Não foi possível carregar as notificações. Tente novamente.';
      }
    }
  }
  async function abrirAvisos() {
    if (!state.auth) {openAuth();return;}
    if (state.auth.role !== 'CLIENTE') return;
    openOverlay('notificationsModal');
    $('notificationsContent').textContent='Carregando notificações...';
    await buscarAvisos(true);
  }
  function progressoPedido(p) {
    if (p.status==='CANCELADO') return '<p class="order-address">Pedido cancelado. Consulte a situação do pagamento acima.</p>';
    const etapas = [
      ['PENDENTE','Recebido'], ['CONFIRMADO','Confirmado'], ['EM_PREPARO','Em preparo'],
      ['SAIU_PARA_ENTREGA','A caminho'], ['ENTREGUE','Entregue']
    ];
    const atual=etapas.findIndex(([status])=>status===p.status);
    return `<div class="order-progress" aria-label="Acompanhamento do pedido">${etapas.map(([,legenda],i)=>
      `<span class="order-progress-step ${i<=atual?'done':''}">${i<=atual?'✓ ':''}${legenda}</span>`).join('')}</div>`;
  }
  async function showOrders() {
    // Contas administrativas acessam o painel pelo mesmo lugar onde
    // clientes abrem seus pedidos. A autorização continua no backend.
    if (state.auth?.role === 'ADMIN') { redirecionarAdministrador(state.auth); return; }
    if (state.demo) { toast('Meus pedidos estará disponível quando o backend estiver rodando.'); return; }
    if (!state.auth) { openAuth(); return; }
    openOverlay('ordersModal'); $('ordersContent').textContent = 'Carregando seus pedidos...';
    const loginDaConsulta = state.auth.token;
    try {
      const orders = await jsonFetch('/pedidos', {headers:{Authorization:`Bearer ${loginDaConsulta}`},cache:'no-store'});
      if (state.auth?.token !== loginDaConsulta) return;
      $('ordersContent').innerHTML = Array.isArray(orders) && orders.length ? orders.map(p => `<article class="order-card"><span class="order-status">${safe(p.status)}</span><h3>Pedido #${safe(p.id)}</h3><div class="order-meta">${safe((p.dataCriacao || '').replace('T',' ').slice(0,16))}</div><ul>${(p.itens || []).map(i=>`<li>${safe(i.quantidade)}× ${safe(i.produtoNome)}</li>`).join('')}</ul><strong>${money(p.total)}</strong>${progressoPedido(p)}${p.enderecoEntrega ? `<p class="order-address">Entrega: ${safe(p.enderecoEntrega)}<br>Subtotal ${money(p.subtotal)} · Frete ${money(p.frete)}</p>` : `<p class="order-address">Pedido antigo: sem endereço/frete</p>`}${p.formaPagamento?`<p class="order-address">${safe(paymentLabels[p.formaPagamento]||p.formaPagamento)} · ${safe(p.formaPagamento==='MERCADO_PAGO_PIX'&&p.statusPagamento==='AGUARDANDO_MP'?'Aguardando Pix':statusPayment[p.statusPagamento]||p.statusPagamento||'')}</p>`:''}${p.formaPagamento==='MERCADO_PAGO' && p.statusPagamento==='AGUARDANDO_MP' && p.status!=='CANCELADO'?`<button class="outline-btn" type="button" data-mp-repay="${safe(p.id)}">Retomar pagamento seguro</button>`:''}${p.formaPagamento==='MERCADO_PAGO_PIX' && p.statusPagamento==='AGUARDANDO_MP' && p.status!=='CANCELADO'?`<button class="outline-btn" type="button" data-mp-pix-repay="${safe(p.id)}">Ver Pix de teste</button>`:''}${['MERCADO_PAGO','MERCADO_PAGO_PIX'].includes(p.formaPagamento)?`<button class="outline-btn" type="button" data-mp-consultar="${safe(p.id)}">Verificar pagamento</button>`:''}</article>`).join('') : '<p class="cart-empty">Você ainda não fez pedidos.</p>';
    } catch (error) {
      if (state.auth?.token !== loginDaConsulta) return;
      $('ordersContent').textContent = error.status === 401 ? 'Sua sessão expirou. Faça login novamente.' : `Não foi possível carregar os pedidos: ${error.message}`;
    }
  }
  const authorized = () => ({Authorization:`Bearer ${state.auth.token}`});
  async function loadPaymentConfig() {
    try {
      const config=await jsonFetch('/pagamentos/configuracao');
      state.pixSandbox=!!config.pixSandboxHabilitado;
      state.mpEnabled=!!config.mercadoPagoHabilitado;
      state.mpSandbox=!!config.mercadoPagoTeste;
      state.mpPixEnabled=!!config.mercadoPagoPixHabilitado;
      state.checkoutEnabled=config.checkoutHabilitado!==false;
    } catch {state.pixSandbox=false;state.mpEnabled=false;state.mpPixEnabled=false;state.mpSandbox=false;state.checkoutEnabled=false;}
    renderCart();renderSidebar();
    const radio=document.querySelector('input[name="formaPagamento"][value="PIX"]');
    radio.disabled=!state.pixSandbox;
    $('pixOption').classList.toggle('payment-disabled',!state.pixSandbox);
    $('pixOptionHelp').textContent=state.pixSandbox?'Sandbox Asaas disponível para testes.':'Pix antigo indisponível; use o Mercado Pago.';
    const mpRadio=document.querySelector('input[name="formaPagamento"][value="MERCADO_PAGO"]');
    if (mpRadio) {
      mpRadio.disabled=!state.mpEnabled;
      $('mpOption').classList.toggle('payment-disabled',!state.mpEnabled);
      $('mpOptionHelp').textContent=state.mpEnabled?'Cartão no checkout seguro do Mercado Pago.':'Será habilitado após configurar e testar o Mercado Pago.';
    }
    const mpPixRadio=document.querySelector('input[name="formaPagamento"][value="MERCADO_PAGO_PIX"]');
    mpPixRadio.disabled=!state.mpPixEnabled;
    $('mpPixOption').classList.toggle('payment-disabled',!state.mpPixEnabled);
    $('mpPixOptionHelp').textContent=state.mpPixEnabled?'QR Code e Copia e Cola de TESTE. Não efetue transferência real.':'Aguardando liberação da homologação Pix no Mercado Pago.';
    if ((!state.pixSandbox && radio.checked) || (!state.mpPixEnabled && mpPixRadio.checked))
      document.querySelector('input[name="formaPagamento"][value="DINHEIRO"]').checked=true;
    updatePaymentUI();
  }
  function newCheckoutId() {
    if (typeof crypto.randomUUID === 'function') return crypto.randomUUID();
    const data=new Uint8Array(16); crypto.getRandomValues(data);
    data[6]=(data[6]&0x0f)|0x40;data[8]=(data[8]&0x3f)|0x80;
    const h=Array.from(data,x=>x.toString(16).padStart(2,'0')).join('');
    return `${h.slice(0,8)}-${h.slice(8,12)}-${h.slice(12,16)}-${h.slice(16,20)}-${h.slice(20)}`;
  }
  const paymentLabels = {DINHEIRO:'Dinheiro na entrega',CARTAO_ENTREGA:'Cartão na entrega',PIX:'Pix Sandbox',MERCADO_PAGO:'Mercado Pago (cartão)',MERCADO_PAGO_PIX:'Pix Mercado Pago (teste)'};
  const statusPayment = {PENDENTE_NA_ENTREGA:'A receber na entrega',AGUARDANDO_PIX:'Aguardando Pix',AGUARDANDO_MP:'Aguardando Mercado Pago',PAGO:'Pago',CANCELADO:'Cancelado',REEMBOLSO_PENDENTE:'Reembolso pendente'};
  function selectedPayment() { return document.querySelector('input[name="formaPagamento"]:checked')?.value || 'DINHEIRO'; }
  function updatePaymentUI() {
    state.checkoutToken = null;
    sessionStore.remove('chama.checkout.v096');
    const method = selectedPayment();
    const cash = method === 'DINHEIRO';
    $('pixCpfGroup').hidden = method !== 'PIX';
    $('changeGroup').hidden = !cash;
    $('confirmCheckout').textContent = method === 'PIX' ? 'Gerar Pix Asaas de teste →' : method==='MERCADO_PAGO_PIX' ? 'Gerar Pix Mercado Pago de teste →' : method==='MERCADO_PAGO' ? 'Ir para pagamento seguro →' : 'Criar pedido com '+ (cash?'dinheiro':'cartão') +' na entrega →';
  }
  const subtotal = () => cartLines().reduce((sum,{p,quantity})=>sum + Number(p.preco)*quantity,0);
  function labelAddress(a) { return `${a.logradouro}, ${a.numero} — ${a.bairro}, ${a.cidade}/${a.uf}`; }
  function ticketSeguro(url) {
    try {const u=new URL(url);return u.protocol==='https:' &&
      (u.hostname==='mercadopago.com.br'||u.hostname.endsWith('.mercadopago.com.br')||
       u.hostname==='mercadopago.com'||u.hostname.endsWith('.mercadopago.com'));} catch{return false;}
  }
  // Apresentação do Pix: estado visual independente da validação da cobrança no servidor.
  function atualizarStatusVisualPixMP(pago, mensagem) {
    $('mpPixStatusBadge').dataset.state=pago?'paid':'waiting';
    $('mpPixStatusBadge').textContent=pago?'Pagamento confirmado':'Aguardando pagamento';
    $('mpPixStatus').textContent=mensagem;
  }
  function renderPixMP(data) {
    if (!data || data.ambiente !== 'TESTE' || !Number.isSafeInteger(Number(data.pedidoId)))
      throw new Error('Resposta Pix insegura ou inválida');
    state.mpPixPedidoId=Number(data.pedidoId);
    $('mpPixOrderNumber').textContent=`Pedido #${state.mpPixPedidoId}`;
    $('mpPixError').textContent='';$('mpPixError').hidden=true;
    $('mpPixCode').value=data.codigoCopiaCola||'';
    $('mpPixCopy').disabled=!$('mpPixCode').value;
    $('mpPixCopyLabel').textContent='Copiar código de teste';
    $('mpPixCopyFeedback').textContent='';
    $('mpPixQr').hidden=true;
    $('mpPixQr').removeAttribute('src');
    $('mpPixQrFallback').hidden=false;
    if (data.qrCodeBase64 && data.qrCodeBase64.length <= 200000 && /^[A-Za-z0-9+/=]+$/.test(data.qrCodeBase64)) {
      $('mpPixQr').src='data:image/png;base64,'+data.qrCodeBase64;
      $('mpPixQr').hidden=false;
      $('mpPixQrFallback').hidden=true;
    }
    $('mpPixTicket').hidden=!ticketSeguro(data.ticketUrl);
    if (!$('mpPixTicket').hidden) $('mpPixTicket').href=data.ticketUrl;
    else $('mpPixTicket').removeAttribute('href');
    atualizarStatusVisualPixMP(false,'Cobrança de teste criada. Aguardando confirmação autenticada do Mercado Pago.');
    openOverlay('mpPixModal');
  }
  async function recuperarPixMP(id) {
    if (!state.auth) return;
    const token=state.auth.token;
    try {
      const data=await jsonFetch(`/pedidos/${Number(id)}/mercadopago-pix`,{headers:authorized(),cache:'no-store'});
      if(state.auth?.token===token) renderPixMP(data);
    } catch (error) {if(state.auth?.token===token) toast('Não foi possível obter o Pix: '+error.message);}
  }
  async function consultarPixMP() {
    if (!state.auth || !state.mpPixPedidoId) return;
    const botao=$('mpPixCheck');
    if (botao.disabled) return;
    const textoOriginal=botao.innerHTML;
    const pedidoId=state.mpPixPedidoId;
    const token=state.auth.token;
    botao.disabled=true;
    botao.textContent='Consultando pagamento...';
    $('mpPixError').textContent='';$('mpPixError').hidden=true;
    try {
      const data=await jsonFetch(`/pedidos/${pedidoId}/mercadopago/consultar`,{method:'POST',headers:authorized()});
      if(state.auth?.token!==token || state.mpPixPedidoId!==pedidoId) return;
      atualizarStatusVisualPixMP(data.status==='PAGO',data.status==='PAGO'
        ?'Pagamento confirmado pela consulta autenticada à API do Mercado Pago.'
        :'O Mercado Pago ainda não confirmou o pagamento desta cobrança de teste.');
    } catch(error) {
      if(state.auth?.token!==token || state.mpPixPedidoId!==pedidoId) return;
      $('mpPixError').textContent='Não foi possível consultar o pagamento: '+error.message;
      $('mpPixError').hidden=false;
    } finally {botao.disabled=false;botao.innerHTML=textoOriginal;}
  }
  async function openPix(id, cpf) {
    state.pixPedidoId=id;
    state.pixCpfTemp=cpf || null;
    $('pixCode').value=''; $('pixQr').hidden=true; $('pixError').textContent='';
    openOverlay('pixModal');
    try {
      const data=await jsonFetch(`/pedidos/${id}/pix`,{method:'POST',headers:authorized(),body:JSON.stringify({cpfPagador:cpf})});
      $('pixCode').value=data.codigoCopiaCola||'';
      if (data.qrCodeBase64 && /^[A-Za-z0-9+/=]+$/.test(data.qrCodeBase64)) {
        $('pixQr').src='data:image/png;base64,'+data.qrCodeBase64;
        $('pixQr').hidden=false;
      }
      $('pixStatus').textContent='Aguardando confirmação autenticada do Asaas Sandbox.';
    } catch(error) {
      $('pixError').textContent='Pedido criado, mas não foi possível obter o Pix Sandbox: '+error.message;
      $('pixStatus').textContent='Aguarde ou tente novamente. O estoque permanece reservado até cancelamento pelo ADMIN.';
    }
  }
  async function checkPix() {
    if (!state.auth || !state.pixPedidoId) return;
    try {
      const p=await jsonFetch(`/pedidos/${state.pixPedidoId}`,{headers:authorized(),cache:'no-store'});
      $('pixStatus').textContent = p.statusPagamento==='PAGO' ? 'Pagamento confirmado pelo provedor!' :
        p.statusPagamento==='REEMBOLSO_PENDENTE' ? 'Pagamento após cancelamento: contate a adega para reembolso.' :
        'Ainda aguardando confirmação do Pix Sandbox.';
    } catch(error) { $('pixError').textContent='Não foi possível consultar o pagamento: '+error.message; }
  }
  function renderAddresses() {
    $('addressList').innerHTML = state.addresses.length ? state.addresses.map(a =>
      `<div class="address-entry"><label><input type="radio" name="deliveryAddress" value="${safe(a.id)}" ${String(state.selectedAddressId)===String(a.id)?'checked':''}><span>${safe(labelAddress(a))}<small>CEP ${safe(a.cep)}</small></span></label><button type="button" class="address-remove" data-delete-address="${safe(a.id)}" aria-label="Apagar endereço">Excluir</button></div>`).join('')
      : '<p class="address-empty">Nenhum endereço salvo. Cadastre um para consultar bairros atendidos e frete.</p>';
  }
  function updateQuoteUI() {
    const quote = state.quote;
    $('checkoutSubtotal').textContent = money(subtotal());
    $('checkoutTotal').textContent = quote ? money(subtotal()+Number(quote.frete)) : 'A calcular';
    $('confirmCheckout').disabled = !quote || !cartLines().length || state.demo || !state.checkoutEnabled ||
      (isMinor() && cartLines().some(({p}) => requiresAdult(p)));
    if (quote) $('shippingQuote').textContent = `✓ Entrega disponível em ${quote.bairro}, ${quote.cidade}/${quote.uf}. Frete: ${money(quote.frete)}.`;
  }
  async function chooseAddress(id) {
    state.checkoutToken = null;
    sessionStore.remove('chama.checkout.v096');
    state.selectedAddressId = Number(id);
    state.quote = null;
    renderAddresses();
    $('shippingQuote').textContent = 'Calculando frete...';
    updateQuoteUI();
    const tokenDaConsulta = state.auth?.token;
    try {
      const quote = await jsonFetch(`/entrega/cotacao?enderecoId=${encodeURIComponent(id)}`, {headers:authorized(),cache:'no-store'});
      if (state.auth?.token !== tokenDaConsulta || String(state.selectedAddressId) !== String(id)) return;
      state.quote = quote;
      updateQuoteUI();
      const current = state.addresses.find(a=>String(a.id)===String(id));
      if (current) {
        $('deliveryLocation').textContent = `${current.bairro}, ${current.cidade}`;
        $('addressShortcutStatus').textContent = `${labelAddress(current)} · Frete ${money(quote.frete)}`;
        $('manageAddressesBtn').innerHTML = 'Gerenciar endereços <span aria-hidden="true">→</span>';
      }
    } catch (error) {
      if (state.auth?.token !== tokenDaConsulta || String(state.selectedAddressId) !== String(id)) return;
      $('shippingQuote').textContent = error.message || 'Não foi possível calcular o frete.';
      $('addressShortcutStatus').textContent = 'Endereço salvo. Consulte a cobertura ou peça ao ADMIN para cadastrar o bairro.';
      updateQuoteUI();
    }
  }
  async function openAddresses() {
    if (state.demo) { toast('Cadastro de endereço só funciona com Spring Boot e MySQL ligados.'); return; }
    if (!state.auth) { closeOverlay(); openAuth(); state.pendingAddress=true; return; }
    openOverlay('addressModal');
    $('addressError').textContent = '';
    $('manageAddressesBtn').textContent = 'Gerenciar endereços →';
    $('addressList').textContent = 'Carregando endereços...';
    state.quote = null;
    $('shippingQuote').textContent = 'Selecione um endereço para calcular o frete.';
    updateQuoteUI();
    const tokenDaConsulta = state.auth.token;
    try {
      const enderecosDaConta = await jsonFetch('/enderecos',{headers:authorized(),cache:'no-store'});
      if (state.auth?.token !== tokenDaConsulta) return;
      state.addresses = enderecosDaConta;
      renderAddresses();
      if (state.addresses.length) {
        if (!state.addresses.some(a=>a.id===state.selectedAddressId)) state.selectedAddressId=state.addresses[0].id;
        await chooseAddress(state.selectedAddressId);
      } else {
        state.selectedAddressId=null;
        $('addressDetails').open=true;
        $('addressShortcutStatus').textContent = 'Nenhum endereço salvo. Clique em Cadastrar endereço para começar.';
      }
    } catch (error) {
      if (state.auth?.token !== tokenDaConsulta) return;
      $('addressList').textContent='';
      $('addressError').textContent=`Falha ao carregar endereços: ${error.message}`;
    }
  }
  async function saveAddress(event) {
    event.preventDefault();
    $('addressSave').disabled=true; $('addressError').textContent='';
    const loginQueSalvou = state.auth?.token;
    if (!loginQueSalvou) { $('addressSave').disabled=false; return; }
    const form=new FormData($('addressForm'));
    const body=Object.fromEntries(form.entries());
    try {
      const data=await jsonFetch('/enderecos',{method:'POST',headers:authorized(),body:JSON.stringify(body)});
      if (state.auth?.token !== loginQueSalvou) return;
      state.addresses.unshift(data);
      $('addressDetails').open=false;
      $('addressForm').reset();
      await chooseAddress(data.id);
      toast('Endereço salvo!');
    } catch(error) {
      if (state.auth?.token === loginQueSalvou)
        $('addressError').textContent=`Não foi possível salvar: ${error.message}`;
    } finally { $('addressSave').disabled=false; }
  }
  async function removeAddress(id) {
    if (!confirm('Excluir este endereço da sua lista? Pedidos anteriores manterão o endereço registrado.')) return;
    const loginQueExcluiu = state.auth?.token;
    if (!loginQueExcluiu) return;
    try {
      await fetchDeleteAddress(id);
      if (state.auth?.token !== loginQueExcluiu) return;
      state.addresses = state.addresses.filter(a=>String(a.id)!==String(id));
      if (String(state.selectedAddressId)===String(id)) {
        state.selectedAddressId=null; state.quote=null;
        $('deliveryLocation').textContent='Área de entrega a definir';
        $('addressShortcutStatus').textContent='Selecione ou cadastre outro endereço para consultar o frete.';
        $('shippingQuote').textContent='Selecione um endereço para calcular o frete.';
      }
      renderAddresses(); updateQuoteUI();
      if (state.addresses.length && !state.selectedAddressId) await chooseAddress(state.addresses[0].id);
    } catch(error) {
      if (state.auth?.token === loginQueExcluiu)
        $('addressError').textContent=`Falha ao excluir: ${error.message}`;
    }
  }
  async function fetchDeleteAddress(id) {
    const response=await fetch(`/enderecos/${encodeURIComponent(id)}`,{method:'DELETE',headers:authorized()});
    if (!response.ok) throw new Error(`HTTP ${response.status}`);
  }
  async function handleCheckout() {
    if (!cartLines().length) return;
    if (!state.demo && !state.checkoutEnabled) {toast('Pedidos pausados: ambiente de homologação.');return;}
    if (state.demo) {
      state.cart={};saveCart();closeOverlay();toast('Pedido simulado! Nenhuma compra ou cobrança realizada.');return;
    }
    if (!state.auth) {closeOverlay();openAuth();state.pendingCheckout=true;return;}
    await openAddresses();
  }
  async function confirmTestOrder() {
    if (!state.quote || !state.selectedAddressId || !cartLines().length || !state.auth) return;
    if (!state.checkoutEnabled) {$('addressError').textContent='Pedidos pausados enquanto a loja está em homologação.';return;}
    const loginQueConfirmou = state.auth.token;
    try {
      const idade = await jsonFetch('/usuarios/maioridade', {headers:authorized()});
      if (state.auth?.token !== loginQueConfirmou) return;
      state.ageStatus=idade;
      if (cartLines().some(({p})=>requiresAdult(p))) {
        if (!idade.dataNascimentoInformada) {
          $('ageError').textContent = '';
          $('ageForm').reset();
          $('ageModal').hidden = false;
          $('ageBirthInput').focus();
          return;
        }
        if (!idade.maioridadeConfirmada) {
          applyAgeRestrictions();
          $('addressError').textContent = 'Este pedido contém álcool, permitido apenas para maiores de 18 anos. Você pode pedir refrigerante, suco e água.';
          return;
        }
      }
    } catch(error) {
      if (state.auth?.token === loginQueConfirmou)
        $('addressError').textContent = 'Não foi possível conferir a idade: ' + error.message;
      return;
    }
    if (state.auth?.token !== loginQueConfirmou) return;
    const formaPagamento = selectedPayment();
    if (formaPagamento === 'PIX' && !state.pixSandbox) {
      $('addressError').textContent='Pix Sandbox não foi configurado.';return;
    }
    const cpfPix = formaPagamento === 'PIX' ? $('pixCpf').value.replace(/\D/g,'') : '';
    if (formaPagamento === 'PIX' && !/^\d{11}$/.test(cpfPix)) {
      $('addressError').textContent='Digite um CPF de homologação com 11 dígitos.';return;
    }
    const trocoTexto = $('trocoPara').value.trim();
    const trocoPara = formaPagamento === 'DINHEIRO' && trocoTexto ? Number(trocoTexto) : null;
    if (trocoPara !== null && (!Number.isFinite(trocoPara) || trocoPara < subtotal() + Number(state.quote.frete))) {
      $('addressError').textContent = 'Para pedir troco, informe um valor igual ou superior ao total do pedido.';return;
    }
    if (formaPagamento==='MERCADO_PAGO_PIX' && !state.mpPixEnabled) {
      $('addressError').textContent='Pix Mercado Pago não habilitado para teste.';return;
    }
    if (formaPagamento==='MERCADO_PAGO' && !state.mpEnabled) {
      $('addressError').textContent='Mercado Pago indisponível neste momento.';return;
    }
    const confirmaTexto = formaPagamento==='MERCADO_PAGO_PIX'
      ? 'Gerar pedido Pix de TESTE? O estoque sera reservado. NAO pague usando banco ou dinheiro real.'
      : 'Confirmar pedido? Forma de pagamento: '+paymentLabels[formaPagamento]+'. O estoque sera reservado.';
    if (!window.confirm(confirmaTexto)) return;
    $('confirmCheckout').disabled=true;
    state.checkoutToken ||= sessionStore.get('chama.checkout.v096') || newCheckoutId();
    sessionStore.set('chama.checkout.v096',state.checkoutToken);
    try {
      const entries=cartLines();
      const result=await jsonFetch(formaPagamento==='MERCADO_PAGO'?'/pedidos/checkout-mercadopago':formaPagamento==='MERCADO_PAGO_PIX'?'/pedidos/checkout-mercadopago-pix':'/pedidos/checkout',{method:'POST',headers:authorized(),body:JSON.stringify({
        enderecoId:state.selectedAddressId,
        formaPagamento,
        trocoPara,
        checkoutToken:state.checkoutToken,
        itens:entries.map(({p,quantity})=>({produtoId:p.id,quantidade:quantity}))
      })});
      if (state.auth?.token !== loginQueConfirmou) return;
      if (formaPagamento==='MERCADO_PAGO') {
        if (!/^https:\/\/(?:[a-z0-9-]+\.)*mercadopago\.com(?:\.br)?\//i.test(result.checkoutUrl||''))
          throw new Error('Link do Mercado Pago inválido. O pedido pode ter sido criado; consulte Meus pedidos.');
        state.checkoutToken=null;state.cart={};saveCart();closeOverlay();
        // Redirecionamento ao ambiente hospedado; dados de cartão não passam pelo Chama.
        window.location.assign(result.checkoutUrl);
        return;
      }
      if (formaPagamento==='MERCADO_PAGO_PIX') {
        state.checkoutToken=null;state.cart={};saveCart();closeOverlay();
        renderPixMP(result);await loadProducts();return;
      }
      state.checkoutToken=null;state.cart={};saveCart();closeOverlay();
      toast(`Pedido #${result.id} registrado com ${paymentLabels[formaPagamento]}! Total ${money(result.total)}. Pagamento pendente.`);
      await loadProducts();
      if (formaPagamento === 'PIX') {
        state.pixPedidoId=result.id;
        state.pixCpfTemp=cpfPix;
        $('pixCpf').value='';
        await openPix(result.id,cpfPix);
      }
    } catch(error) {
      if (state.auth?.token === loginQueConfirmou) {
        $('addressError').textContent=error.status===401?'Sessão expirada. Faça login novamente.':
          error.status===409?'Estoque mudou enquanto você comprava. Atualizamos os produtos; revise seu carrinho.':`Pedido não criado: ${error.message}`;
        if (error.status===409) await loadProducts();
      }
    } finally { if (state.auth?.token === loginQueConfirmou) updateQuoteUI(); }
  }
  function bind() {
    $('themeToggle').addEventListener('click', () => {
      setTheme(document.documentElement.dataset.theme === 'light' ? 'dark' : 'light');
    });
    window.addEventListener('storage', event => {
      if (event.key === 'chama.theme.v1') setTheme(event.newValue === 'light' ? 'light' : 'dark');
    });
    $('searchInput').addEventListener('input',e=>{state.search=e.target.value;renderProducts();});
    $('searchInput').addEventListener('focus',renderSearchSuggestions);
    $('searchInput').addEventListener('keydown',event => {
      if (event.key === 'Escape') {if (!$('searchSuggestions').hidden) {event.preventDefault();event.stopPropagation();fecharSugestoes();}return;}
      if ($('searchSuggestions').hidden || !sugestoesAtuais.length) return;
      if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
        event.preventDefault();
        sugestaoAtiva = event.key === 'ArrowDown'
          ? (sugestaoAtiva + 1) % sugestoesAtuais.length
          : (sugestaoAtiva <= 0 ? sugestoesAtuais.length - 1 : sugestaoAtiva - 1);
        atualizarSugestaoAtiva();
      } else if (event.key === 'Enter' && sugestaoAtiva >= 0) {
        event.preventDefault();
        selecionarSugestao(sugestoesAtuais[sugestaoAtiva].id);
      } else if (event.key === 'Tab') fecharSugestoes();
    });
    $('searchSuggestions').addEventListener('click',event => {
      const item = event.target.closest('[data-suggestion-id]');
      if (item) selecionarSugestao(item.dataset.suggestionId);
    });
    document.addEventListener('pointerdown',event => {
      if (!event.target.closest('#searchBox')) fecharSugestoes();
    });
    document.addEventListener('focusin',event => {
      if (!event.target.closest('#searchBox')) fecharSugestoes();
    });
    $('categoryList').addEventListener('click',e=>{const b=e.target.closest('[data-category]');if(b){state.category=b.dataset.category;renderCategories();renderProducts();}});
    $('productGrid').addEventListener('click',e=>{const b=e.target.closest('[data-add]');const fav=e.target.closest('[data-favorite]');if(b)addToCart(b.dataset.add);if(fav){const id=String(fav.dataset.favorite);state.favorites.has(id)?state.favorites.delete(id):state.favorites.add(id);try{localStorage.setItem('chama.favorites.v1',JSON.stringify([...state.favorites]));}catch{}renderProducts();}});
    $('cartBtn').addEventListener('click',()=>openOverlay('cartDrawer'));
    $('mobileCartBtn').addEventListener('click',()=>openOverlay('cartDrawer'));
    $('sidebarCheckout').addEventListener('click',()=>openOverlay('cartDrawer'));
    $('sidebarItems').addEventListener('click',e=>{const ch=e.target.closest('[data-change]');if(ch)cartChange(ch.dataset.change,Number(ch.dataset.delta));});
    $('cartItems').addEventListener('click',e=>{const ch=e.target.closest('[data-change]');const rm=e.target.closest('[data-remove]');if(ch)cartChange(ch.dataset.change,Number(ch.dataset.delta));if(rm){delete state.cart[rm.dataset.remove];saveCart();renderCart();}});
    $('checkoutBtn').addEventListener('click',handleCheckout);
    $('addressBtn').addEventListener('click',openAddresses);
    $('manageAddressesBtn').addEventListener('click',openAddresses);
    $('newAddressBtn').addEventListener('click',()=>{
      $('addressDetails').open = true;
      $('addressStreet').focus();
    });
    $('addressForm').addEventListener('submit',saveAddress);
    $('addressList').addEventListener('change', e => {if(e.target.name==='deliveryAddress')chooseAddress(e.target.value);});
    $('refreshQuote').addEventListener('click',()=>{if(state.selectedAddressId)chooseAddress(state.selectedAddressId);else toast('Cadastre um endereço para calcular o frete.');});
    $('addressList').addEventListener('click', e => {const b=e.target.closest('[data-delete-address]');if(b)removeAddress(b.dataset.deleteAddress);});
    $('confirmCheckout').addEventListener('click',confirmTestOrder);
    document.querySelectorAll('input[name="formaPagamento"]').forEach(r=>r.addEventListener('change',updatePaymentUI));
    updatePaymentUI();
    $('pixCopy').addEventListener('click',async()=>{if($('pixCode').value){try{await navigator.clipboard.writeText($('pixCode').value);toast('Pix copiado!');}catch{toast('Copie o código manualmente.');}}});
    $('pixRefresh').addEventListener('click',checkPix);
    $('mpPixCheck').addEventListener('click',consultarPixMP);
    $('mpPixQr').addEventListener('error',()=>{
      $('mpPixQr').hidden=true;
      $('mpPixQrFallback').hidden=false;
    });
    let mpPixCopyTimer;
    $('mpPixCopy').addEventListener('click',async()=>{
      const codigo=$('mpPixCode').value;
      if(!codigo) return;
      try {
        await navigator.clipboard.writeText(codigo);
        $('mpPixCopyLabel').textContent='Código copiado! ✓';
        $('mpPixCopyFeedback').textContent='Código de teste copiado para a área de transferência.';
        toast('Código Pix de teste copiado!');
        clearTimeout(mpPixCopyTimer);
        mpPixCopyTimer=setTimeout(()=>{
          $('mpPixCopyLabel').textContent='Copiar código de teste';
          $('mpPixCopyFeedback').textContent='';
        },2500);
      } catch {
        $('mpPixCode').focus();$('mpPixCode').select();
        $('mpPixCopyFeedback').textContent='Cópia automática indisponível. Use Ctrl+C para copiar o texto selecionado.';
        toast('Selecione e copie o código manualmente.');
      }
    });
    $('pixRetry').addEventListener('click',()=>{
      if (!state.pixPedidoId) return;
      const cpf=state.pixCpfTemp || window.prompt('Informe novamente o CPF de homologação (11 dígitos):');
      if (cpf) openPix(state.pixPedidoId,cpf.replace(/\D/g,''));
    });
    $('ordersContent').addEventListener('click',async event=>{
      const check=event.target.closest('[data-mp-consultar]');
      if (check && state.auth) {
        check.disabled=true;
        try {
          const data=await jsonFetch(`/pedidos/${Number(check.dataset.mpConsultar)}/mercadopago/consultar`,{method:'POST',headers:authorized()});
          toast(data.status==='PAGO'?'Pagamento confirmado pelo Mercado Pago!':'Pagamento ainda não confirmado.');
          await showOrders();
        } catch(e){toast('Não foi possível conferir o pagamento: '+e.message);check.disabled=false;}
        return;
      }
      const pixBtn=event.target.closest('[data-mp-pix-repay]');
      if(pixBtn && state.auth){pixBtn.disabled=true;await recuperarPixMP(pixBtn.dataset.mpPixRepay);pixBtn.disabled=false;return;}
      const btn=event.target.closest('[data-mp-repay]'); if (!btn || !state.auth) return;
      btn.disabled=true;
      try {
        const id=Number(btn.dataset.mpRepay);
        const data=await jsonFetch(`/pedidos/${id}/mercadopago`,{headers:authorized()});
        if (!/^https:\/\/(?:[a-z0-9-]+\.)*mercadopago\.com(?:\.br)?\//i.test(data.checkoutUrl||'')) throw new Error('Endereço de pagamento inválido');
        window.location.assign(data.checkoutUrl);
      } catch(e){toast('Não foi possível retomar o pagamento: '+e.message);btn.disabled=false;}
    });
    $('notificationsBtn').addEventListener('click',abrirAvisos);
    $('mobileNotificationsBtn').addEventListener('click',abrirAvisos);
    $('notificationsContent').addEventListener('click',async (event) => {
      const btn=event.target.closest('[data-ler-aviso]');
      if (!btn || !state.auth) return;
      btn.disabled=true;
      try {
        await jsonFetch(`/notificacoes/${Number(btn.dataset.lerAviso)}/lida`,
            {method:'PATCH',headers:authorized()});
        await buscarAvisos(true);
      } catch { btn.disabled=false; toast('Não foi possível marcar como lida.'); }
    });
    $('notificationsReadAll').addEventListener('click',async () => {
      if (!state.auth) return;
      $('notificationsReadAll').disabled=true;
      try {
        await jsonFetch('/notificacoes/ler-todas',{method:'PATCH',headers:authorized()});
        await buscarAvisos(true);
      } catch { toast('Não foi possível marcar as notificações como lidas.'); }
      finally {$('notificationsReadAll').disabled=false;}
    });
    document.addEventListener('visibilitychange',()=>{if (!document.hidden) void buscarAvisos(false);});
    $('ordersBtn').addEventListener('click',showOrders);
    $('mobileOrdersBtn').addEventListener('click',showOrders);
    $('accountBtn').addEventListener('click',abrirPerfil);
    $('mobileAccountBtn').addEventListener('click',abrirPerfil);
    $('profileLogout').addEventListener('click',sairDaConta);
    $('profileOrders').addEventListener('click',showOrders);
    $('profileAddresses').addEventListener('click',openAddresses);
    $('profileNameForm').addEventListener('submit',salvarNomePerfil);
    $('profilePasswordForm').addEventListener('submit',alterarSenhaPerfil);
    $('profilePhotoInput').addEventListener('change',enviarFotoPerfil);
    $('profileRemovePhoto').addEventListener('click',removerFotoPerfil);
    $('profileThemeToggle').addEventListener('click',()=>setTheme(document.documentElement.dataset.theme==='light'?'dark':'light'));
    function viewCombos(){
      const comboCategory=state.products.find(p=>p.combo && p.ativo!==false)?.categoria?.nome;
      state.category=comboCategory||'Todas';state.search='';$('searchInput').value='';
      renderCategories();renderProducts();document.getElementById('catalogo').scrollIntoView({behavior:'smooth'});
      if(!comboCategory)toast('Ainda não há combos ativos. Cadastre-os em Produtos e estoque no painel ADM.');
    }
    $('comboBtn').addEventListener('click',viewCombos);
    $('mobileComboBtn').addEventListener('click',viewCombos);
    $('backdrop').addEventListener('click',closeOverlay);
    document.querySelectorAll('[data-close]').forEach(b=>b.addEventListener('click',closeOverlay));
    document.addEventListener('keydown',e=>{if(e.key==='Escape') {if (!$('ageModal').hidden) $('ageModal').hidden=true;else closeOverlay();}});
    $('authForm').addEventListener('submit',handleAuth);
    $('loginTab').addEventListener('click',()=>setAuthMode('login'));
    $('signupTab').addEventListener('click',()=>setAuthMode('signup'));
    $('reloadBtn').addEventListener('click',async()=>{await loadProducts();toast(state.demo ? 'Modo demonstração.' : state.products.length?'Produtos atualizados!':'Se a API estiver lenta, tente novamente em instantes.');});
    $('closeAge').addEventListener('click',()=>{$('ageModal').hidden=true;});
    $('ageForm').addEventListener('submit',async event=>{
      event.preventDefault();
      $('ageSubmit').disabled=true; $('ageError').textContent='';
      try {
        const status = await jsonFetch('/usuarios/maioridade', {method:'POST',headers:authorized(),body:JSON.stringify({dataNascimento:$('ageBirthInput').value})});
        state.ageStatus=status;
        $('ageModal').hidden=true;
        applyAgeRestrictions();
        toast(status.maioridadeConfirmada ? 'Data registrada. Agora você pode confirmar o pedido.' : 'Data registrada. Você pode comprar somente bebidas sem álcool.');
      } catch(error) { $('ageError').textContent=error.message; }
      finally { $('ageSubmit').disabled=false; }
    });
  }
  function init() {
    // Corrige também logins ENTREGADOR realizados antes de instalar esta versão.
    if (redirecionarEntregador(state.auth)) return;
    if (redirecionarAdministrador(state.auth)) return;
    bind();setTheme(document.documentElement.dataset.theme === 'light' ? 'light' : 'dark');updateAccount();renderCartCount();
    const mpReturn=new URLSearchParams(location.search).get('mp_return');
    if (['success','failure','pending'].includes(mpReturn)) {
      // Nunca afirmar PAGO baseado em parâmetros da URL! Somente API autenticada.
      const mensagem=mpReturn==='success'?'Pagamento enviado. Consulte Meus pedidos para verificar a confirmação.':
        mpReturn==='pending'?'Pagamento pendente. Consulte Meus pedidos.':'Pagamento não concluído. Use Meus pedidos para tentar novamente.';
      setTimeout(()=>toast(mensagem),250);
      window.history.replaceState({},'',location.pathname);
    }
    loadProducts();loadPaymentConfig(); if(state.auth) { void carregarFotoPerfil(); iniciarAvisos(); }
  }
  init();
})();
