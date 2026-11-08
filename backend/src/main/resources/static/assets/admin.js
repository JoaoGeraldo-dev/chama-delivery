'use strict';
(() => {
  const $ = id => document.getElementById(id);
  const money = n => new Intl.NumberFormat('pt-BR',{style:'currency',currency:'BRL'}).format(Number(n)||0);
  const safe = s => String(s??'').replace(/[&<>"']/g, c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  const statuses = ['PENDENTE','CONFIRMADO','EM_PREPARO','SAIU_PARA_ENTREGA','ENTREGUE','CANCELADO'];
  let token = '';
  let zonesCache = [];
  let motoboys = [];
  let ordersCache = [];
  let productsCache = [];
  let categoriesCache = [];
  const module = document.body.dataset.module || 'pedidos';
  const key = 'chama.admin.auth.v1';
  try { token = sessionStorage.getItem(key)||''; } catch {}
  const say = m => { $('notice').textContent = m; };
  function logout(message='') { token=''; try {sessionStorage.removeItem(key);}catch{} $('dashboard').hidden=true; $('loginBox').hidden=false; $('loginError').textContent=message; }
  async function api(path,options={}){
    const res=await fetch(path,{...options,headers:{'Accept':'application/json', ...(options.body?{'Content-Type':'application/json'}:{}),...(token?{'Authorization':`Bearer ${token}`}:{})}});
    const text=await res.text(); let data; try{data=text?JSON.parse(text):null;}catch{data=null;}
    if(!res.ok){const error=new Error(data?.detail||data?.message||`Erro HTTP ${res.status}`);error.status=res.status;throw error;}
    return data;
  }
  const paymentLabels={DINHEIRO:'Dinheiro na entrega',CARTAO_ENTREGA:'Cartão na entrega',PIX:'Pix Asaas',MERCADO_PAGO:'Mercado Pago',MERCADO_PAGO_PIX:'Pix Mercado Pago (teste)'};
  const paymentStatuses={PENDENTE_NA_ENTREGA:'A receber',AGUARDANDO_PIX:'Aguardando Pix',AGUARDANDO_MP:'Aguardando Mercado Pago',PAGO:'Pago',REEMBOLSO_PENDENTE:'Reembolso pendente',CANCELADO:'Cancelado'};
  const nextStatus = s=>({PENDENTE:'CONFIRMADO',CONFIRMADO:'EM_PREPARO',EM_PREPARO:'SAIU_PARA_ENTREGA',SAIU_PARA_ENTREGA:'ENTREGUE'})[s]||null;
  function showOrders(list){
    // CANCELADO permanece no MySQL para auditoria e devolução de estoque, mas sai da fila padrão.
    ordersCache = Array.isArray(list) ? list : [];
    const hiddenCanceled = ordersCache.filter(p=>p.status==='CANCELADO').length;
    $('canceledCount').textContent = `${hiddenCanceled} cancelado(s) ${$('showCanceled').checked?'no histórico':'oculto(s)'}`;
    const visible = $('showCanceled').checked ? ordersCache : ordersCache.filter(p=>p.status!=='CANCELADO');
    $('totalOrders').textContent = visible.length;
    $('pendingOrders').textContent = visible.filter(p=>p.status==='PENDENTE').length;
    $('activeOrders').textContent = visible.filter(p=>!['PENDENTE','CANCELADO','ENTREGUE'].includes(p.status)).length;
    $('orders').innerHTML=visible.length?visible.map(p=>{
      const next=nextStatus(p.status);
      // Confirmação final deve ocorrer na tela do entregador (com verificação de maioridade para álcool).
      const cancellable=!['CANCELADO','ENTREGUE'].includes(p.status);
      const waitingPix = ['PIX','MERCADO_PAGO','MERCADO_PAGO_PIX'].includes(p.formaPagamento) && p.statusPagamento !== 'PAGO';
      const assignable=['CONFIRMADO','EM_PREPARO'].includes(p.status) && !!p.enderecoEntrega && !waitingPix;
      const selectOptions=motoboys.map(m=>`<option value="${safe(m.id)}" ${Number(p.entregadorId)===Number(m.id)?'selected':''}>${safe(m.nome)}</option>`).join('');
      const assignment=assignable ? `<div class="assign-row"><label for="assign-${safe(p.id)}">Motoboy</label><select id="assign-${safe(p.id)}" data-driver-select="${safe(p.id)}"><option value="">Selecione...</option>${selectOptions}</select><button class="secondary" data-assign="${safe(p.id)}" type="button">Atribuir</button></div>` : '';
      const needsPayment = ['DINHEIRO','CARTAO_ENTREGA'].includes(p.formaPagamento) &&
        p.statusPagamento==='PENDENTE_NA_ENTREGA' && p.status!=='CANCELADO';
      const refundAction=['MERCADO_PAGO','MERCADO_PAGO_PIX'].includes(p.formaPagamento) && p.status==='CANCELADO' &&
        p.statusPagamento==='REEMBOLSO_PENDENTE' ?
        `<button type="button" class="secondary" data-mp-refund="${safe(p.id)}">Solicitar reembolso integral MP</button>` : '';
      const reconcileAction=['MERCADO_PAGO','MERCADO_PAGO_PIX'].includes(p.formaPagamento) ?
        `<button type="button" class="secondary" data-mp-verify="${safe(p.id)}">Verificar pagamento MP</button>` : '';
      const receiveAction= needsPayment ? `<button type="button" class="secondary" data-receive="${safe(p.id)}">Confirmar recebimento</button>` : '';
      const paymentLabel=p.formaPagamento ? `<p><strong>Pagamento: ${safe(paymentLabels[p.formaPagamento]||p.formaPagamento)} — ${safe(p.formaPagamento==='MERCADO_PAGO_PIX'&&p.statusPagamento==='AGUARDANDO_MP'?'Aguardando Pix':paymentStatuses[p.statusPagamento]||p.statusPagamento||'')}</strong>${p.trocoPara!=null?` · Troco para ${money(p.trocoPara)}`:''}</p>` : '<p>Pagamento: pedido legado sem registro.</p>';
      const actionNext = !waitingPix && next && next!=='ENTREGUE' ? `<button data-id="${safe(p.id)}" data-status="${safe(next)}" type="button">Avançar para ${safe(next.replaceAll('_',' '))}</button>` : '';
      return `<article class="order"><div class="order-head"><div><h2>Pedido #${safe(p.id)}</h2><p>${safe((p.dataCriacao||'').replace('T',' ').slice(0,16))}</p></div><span class="status">${safe(p.status)}</span></div>
        <ul class="items">${(p.itens||[]).map(i=>`<li>${safe(i.quantidade)}× ${safe(i.produtoNome)} — ${money(i.precoUnitario)}</li>`).join('')}</ul>
        <div class="order-bottom"><div class="order-prices"><strong>${money(p.total)}</strong>${p.enderecoEntrega?`<p class="order-location">${safe(p.enderecoEntrega)}</p><p>Itens: ${money(p.subtotal)} · Frete: ${money(p.frete)}</p>`:'<p>Pedido anterior: sem endereço/frete</p>'}${paymentLabel}<p>Motoboy: ${safe(p.entregadorNome||'não atribuído')}</p>${p.status==='SAIU_PARA_ENTREGA'?'<p>A confirmação final é realizada na área do motoboy.</p>':''}</div><div class="actions">${receiveAction}${reconcileAction}${refundAction}${actionNext}${cancellable?`<button data-id="${safe(p.id)}" data-status="CANCELADO" class="secondary" type="button">Cancelar pedido</button>`:''}</div></div>${assignment}</article>`;
    }).join(''):'<div class="empty">Nenhum pedido nesta visualização.</div>';
  }
  async function refresh(){
    try{
      // Every management page validates the JWT through its own protected ADMIN API.
      // Verificação de ADMIN explícita em todas as páginas, inclusive quando
      // uma API de módulo trata falhas sem propagar exceções.
      const list=await api('/admin/pedidos');
      if (module === 'pedidos') {
        await loadMotoboys(); showOrders(Array.isArray(list)?list:[]);
      } else if (module === 'produtos') await loadInventory();
      else if (module === 'motoboys') await loadMotoboys();
      else if (module === 'frete') await loadZones();
      $('dashboard').hidden=false;$('loginBox').hidden=true;say('');
    }catch(e){if([401,403].includes(e.status))logout('Sua sessão não tem permissão de ADMIN. Entre novamente.');else say(`Não foi possível consultar pedidos: ${e.message}`);}
  }
  $('loginForm').addEventListener('submit', async e=>{
    e.preventDefault();$('loginError').textContent='';
    try {
      const data=await api('/usuarios/login',{method:'POST',body:JSON.stringify({email:$('email').value.trim(),senha:$('senha').value})});
      if(data.role!=='ADMIN'||!data.token) throw new Error('Somente ADMIN pode entrar neste painel.');
      token=data.token;try{sessionStorage.setItem(key,token);}catch{}$('senha').value='';await refresh();
    }catch(e){$('loginError').textContent=e.message;}
  });
  $('refreshBtn').addEventListener('click',refresh);
  $('showCanceled').addEventListener('change',()=>showOrders(ordersCache));
  $('logoutBtn').addEventListener('click',()=>logout('Sessão encerrada.'));
  $('orders').addEventListener('click',async e=>{
    const verify=e.target.closest('[data-mp-verify]');
    if(verify) {
      const id=verify.dataset.mpVerify; verify.disabled=true;
      try {await api(`/admin/pedidos/${id}/mercadopago/consultar`,{method:'POST'}); await refresh();}
      catch(error){say(`Falha ao consultar Mercado Pago #${id}: ${error.message}`);verify.disabled=false;}
      return;
    }
    const refund=e.target.closest('[data-mp-refund]');
    if(refund) {
      const id=refund.dataset.mpRefund;
      if(!confirm(`ATENÇÃO: solicitar reembolso integral REAL do pedido #${id} no Mercado Pago? Não é simulação se as credenciais forem produtivas.`)) return;
      refund.disabled=true;
      try {await api(`/admin/pedidos/${id}/reembolso-mercadopago`,{method:'POST'}); await refresh();}
      catch(error){say(`Falha no reembolso #${id}: ${error.message}. Verifique o status no Mercado Pago antes de repetir.`);refund.disabled=false;}
      return;
    }
    const receive=e.target.closest('[data-receive]');
    if(receive){
      const id=receive.dataset.receive;
      if(!confirm(`Você conferiu o recebimento REAL do dinheiro ou cartão do pedido #${id}?`)) return;
      receive.disabled=true;
      try {await api(`/admin/pedidos/${id}/confirmar-pagamento`,{method:'PATCH'});await refresh();}
      catch(error){say(`Falha ao registrar o pagamento #${id}: ${error.message}`);receive.disabled=false;}
      return;
    }
    const assign=e.target.closest('[data-assign]');
    if(assign){
      const id=assign.dataset.assign;
      const sel=$(`assign-${id}`);
      const entregadorId=Number(sel?.value);
      if(!entregadorId){say('Selecione um motoboy antes de atribuir.');return;}
      assign.disabled=true;
      try{await api(`/admin/motoboys/pedidos/${id}`,{method:'PUT',body:JSON.stringify({entregadorId})});await refresh();}
      catch(error){say(`Não foi possível atribuir o pedido #${id}: ${error.message}`);assign.disabled=false;}
      return;
    }
    const btn=e.target.closest('[data-status]');if(!btn)return;
    const id=btn.dataset.id, status=btn.dataset.status;
    if(!confirm(`Confirmar ${status.replaceAll('_',' ')} para pedido #${id}?`))return;
    btn.disabled=true;
    try {await api(`/admin/pedidos/${id}/status`,{method:'PATCH',body:JSON.stringify({status})}); await refresh();}
    catch(error){say(`Falha ao alterar pedido #${id}: ${error.message}`);btn.disabled=false;}
  });


  async function loadMotoboys(){
    try{
      motoboys=await api('/admin/motoboys');
      $('motoboyList').innerHTML=motoboys.length?motoboys.map(m=>`<div class="zone-card"><div><strong>${safe(m.nome)}</strong><p>${safe(m.email)}</p></div></div>`).join(''):'<p class="empty">Nenhum motoboy cadastrado.</p>';
      $('motoboyNotice').textContent='';
    }catch(error){$('motoboyNotice').textContent=`Falha ao listar motoboys: ${error.message}`;}
  }
  $('motoboyForm').addEventListener('submit',async e=>{
    e.preventDefault();
    const body={nome:$('motoboyNome').value.trim(),email:$('motoboyEmail').value.trim(),senha:$('motoboySenha').value};
    $('saveMotoboy').disabled=true;
    try{await api('/admin/motoboys',{method:'POST',body:JSON.stringify(body)});$('motoboyForm').reset();await refresh();$('motoboyNotice').textContent='Motoboy cadastrado. Informe as credenciais apenas ao responsável.';}
    catch(error){$('motoboyNotice').textContent=`Falha ao cadastrar motoboy: ${error.message}`;}
    finally{$('saveMotoboy').disabled=false;}
  });

  function displayZones(zones) {
    zonesCache=zones;
    $('zoneList').innerHTML=zones.length?zones.map(z=>`<div class="zone-card">
      <div><strong>${safe(z.bairro)}</strong> — ${safe(z.cidade)}/${safe(z.uf)}
      <p>Frete: ${money(z.taxa)} · ${z.ativo?'Ativo':'Desativado'}</p></div>
      <button data-zone-edit="${safe(z.id)}" type="button" class="secondary">Editar</button>
    </div>`).join(''):'<p class="empty">Nenhum bairro cadastrado. Cadastre o primeiro bairro antes de testar a entrega.</p>';
  }
  async function loadZones() {
    try { const result=await api('/admin/entrega/zonas'); displayZones(result);$('zoneNotice').textContent=''; }
    catch(error) { $('zoneNotice').textContent=`Não foi possível listar zonas: ${error.message}`; }
  }
  function resetZoneForm() {
    $('zoneForm').reset();$('zoneForm').dataset.editId='';$('saveZone').textContent='Adicionar bairro';$('cancelEditZone').hidden=true;
  }
  $('zoneForm').addEventListener('submit',async e=>{
    e.preventDefault();
    const id=$('zoneForm').dataset.editId;
    const body={bairro:$('zoneBairro').value.trim(),cidade:$('zoneCidade').value.trim(),uf:$('zoneUf').value.trim().toUpperCase(),taxa:Number($('zoneTaxa').value),ativo:$('zoneAtivo').checked};
    $('saveZone').disabled=true;
    try {
      await api(id?`/admin/entrega/zonas/${id}`:'/admin/entrega/zonas',{method:id?'PUT':'POST',body:JSON.stringify(body)});
      resetZoneForm();await loadZones();$('zoneNotice').textContent='Região salva!';
    } catch(err) { $('zoneNotice').textContent=`Não foi possível salvar: ${err.message}`; }
    finally { $('saveZone').disabled=false; }
  });
  $('zoneList').addEventListener('click',e=>{
    const b=e.target.closest('[data-zone-edit]');if(!b)return;
    const z=zonesCache.find(x=>String(x.id)===b.dataset.zoneEdit);if(!z)return;
    $('zoneForm').dataset.editId=z.id;
    $('zoneBairro').value=z.bairro;$('zoneCidade').value=z.cidade;$('zoneUf').value=z.uf;
    $('zoneTaxa').value=Number(z.taxa).toFixed(2);$('zoneAtivo').checked=z.ativo;
    $('saveZone').textContent='Salvar alterações';$('cancelEditZone').hidden=false;
    $('zoneForm').scrollIntoView({behavior:'smooth',block:'center'});
  });
  $('cancelEditZone').addEventListener('click',resetZoneForm);

  // V09 — painel do catálogo (o backend mantém autorização ADMIN em todos os endpoints).
  const productMessage = text => { $('productNotice').textContent=text; };
  function previewProductImage(url){
    const img=$('productPreview'), msg=$('productPhotoStatus');
    const accepted=typeof url==='string' && (/^\/media\/produtos\/[a-f0-9-]{36}\.(png|jpg)$/i.test(url) || /^assets\/img\/[a-z0-9-]+\.svg$/i.test(url) || /^https:\/\/[a-z0-9./_?&=%+:#-]+$/i.test(url));
    img.hidden=!accepted;img.removeAttribute('src');
    if(accepted){img.src=url;msg.textContent='Imagem vinculada ao produto.';}
    else msg.textContent='Se não houver foto, a loja exibirá uma ilustração.';
  }
  function isComboCategory() {
    return categoriesCache.some(c => String(c.id) === $('productCategory').value &&
      String(c.nome || '').trim().toLocaleLowerCase('pt-BR') === 'combos');
  }
  function montarLinhaCombo(item={}) {
    const row=document.createElement('div');row.className='combo-component-row';
    const select=document.createElement('select');select.className='combo-part-select';
    select.setAttribute('aria-label','Bebida componente do combo');select.required=true;
    const op=document.createElement('option');op.value='';op.textContent='Selecione uma bebida';select.append(op);
    for (const produto of productsCache.filter(p => p.ativo !== false && !p.combo)) {
      const option=document.createElement('option');option.value=String(produto.id);
      option.textContent=produto.nome;select.append(option);
    }
    select.value=String(item.produtoId||'');
    const qtd=document.createElement('input');qtd.className='combo-part-quantity';qtd.type='number';
    qtd.min='1';qtd.max='1000';qtd.step='1';qtd.required=true;qtd.value=String(item.quantidade||1);
    qtd.setAttribute('aria-label','Quantidade da bebida no combo');
    const remove=document.createElement('button');remove.type='button';remove.className='secondary';
    remove.textContent='Remover';remove.addEventListener('click',()=>row.remove());
    row.append(select,qtd,remove);$('comboItems').append(row);
  }
  function mostrarEditorCombo(itens) {
    const combo = isComboCategory();
    $('comboEditor').hidden=!combo;
    $('initialStockWrap').hidden=combo || !!$('productForm').dataset.editId;
    $('productStock').required=!combo && !$('productForm').dataset.editId;
    if(combo && typeof itens !== 'undefined') {
      $('comboItems').replaceChildren();
      (itens?.length ? itens : [{},{},]).forEach(montarLinhaCombo);
    } else if (combo && !$('comboItems').children.length) {
      montarLinhaCombo();montarLinhaCombo();
    }
  }
  $('productCategory').addEventListener('change',()=>mostrarEditorCombo());
  $('addComboItem').addEventListener('click',()=>{
    if($('comboItems').children.length>=30){productMessage('Máximo de 30 componentes.');return;}
    montarLinhaCombo();
  });

  function resetProductForm(){
    $('productForm').reset();$('productForm').dataset.editId='';
    $('productFormTitle').textContent='Cadastrar novo produto';
    $('productSave').textContent='Cadastrar produto';
    $('comboItems').replaceChildren();
    $('initialStockWrap').hidden=false;$('productStock').required=true;
    mostrarEditorCombo([]);
    $('productCancelEdit').hidden=true;$('productEnabled').checked=true;
    $('productImage').value='';$('productPhoto').value='';previewProductImage('');
    $('productEditor').open=true;
  }
  function renderInventory(){
    const list=productsCache.filter(p=>($('productShowInactive').checked || p.ativo!==false) &&
      `${p.nome||''} ${p.categoria?.nome||''}`.toLocaleLowerCase('pt-BR').includes($('productSearch').value.trim().toLocaleLowerCase('pt-BR')));
    $('productTotal').textContent=productsCache.length;
    $('productActive').textContent=productsCache.filter(p=>p.ativo!==false).length;
    $('productOut').textContent=productsCache.filter(p=>Number(p.estoque)===0).length;
    $('productList').innerHTML=list.length?list.map(p=>{
      const img=typeof p.imagemUrl==='string' && (/^\/media\/produtos\/[a-f0-9-]{36}\.(png|jpg)$/i.test(p.imagemUrl)|| /^assets\/img\/[a-z0-9-]+\.svg$/i.test(p.imagemUrl)|| /^https:\/\/[a-z0-9./_?&=%+:#-]+$/i.test(p.imagemUrl)) ? `<img src="${safe(p.imagemUrl)}" alt="" loading="lazy">` : '<span aria-hidden="true">◈</span>';
      const disabled=p.ativo===false;
      const ingredientes = p.combo ? `<p class="combo-ingredients">${(p.comboItens||[]).map(i=>`${safe(i.quantidade)}× ${safe(i.nome)}`).join(' · ')}</p>` : '';
      return `<article class="inventory-card ${disabled?'inactive':''}"><div class="inventory-thumb">${img}</div>
        <div class="inventory-meta"><strong>${safe(p.nome)}</strong><span class="inventory-tag">${disabled?'Inativo':p.restritoMaioridade?'18+':'Sem álcool'}</span>
        <p>${safe(p.categoria?.nome||'Sem categoria')} · ${p.combo?'Combos disponíveis':'Estoque'}: <strong>${safe(p.estoque)}</strong></p>${ingredientes}<div class="inventory-price">${money(p.preco)}</div></div>
        <div class="inventory-manage"><button type="button" class="secondary" data-product-edit="${safe(p.id)}">Editar</button>
          <button type="button" class="secondary" data-product-toggle="${safe(p.id)}">${disabled?'Reativar':'Desativar'}</button>
          <button type="button" class="secondary product-danger" data-product-delete="${safe(p.id)}" title="Só permite excluir produtos que nunca fizeram parte de pedidos">Excluir</button>
          ${p.combo?'':`<label>Qtd. <input aria-label="Quantidade a ajustar: ${safe(p.nome)}" type="number" data-product-quantity="${safe(p.id)}" min="1" step="1" value="1"></label>
          <button type="button" class="secondary" data-product-stock="${safe(p.id)}" data-sign="-1" aria-label="Diminuir estoque">−</button>
          <button type="button" data-product-stock="${safe(p.id)}" data-sign="1" aria-label="Aumentar estoque">+</button>`}</div></article>`;
    }).join(''):'<p class="empty">Nenhum produto nessa pesquisa.</p>';
  }
  async function loadInventory(){
    try{
      const [products,categories]=await Promise.all([api('/admin/produtos'),api('/categorias')]);
      productsCache=Array.isArray(products)?products:[];
      categoriesCache=Array.isArray(categories)?categories:[];
      const current=$('productCategory').value;
      $('productCategory').innerHTML='<option value="">Selecione a categoria</option>'+categoriesCache.map(c=>`<option value="${safe(c.id)}">${safe(c.nome)}</option>`).join('');
      if(categoriesCache.some(c=>String(c.id)===current))$('productCategory').value=current;
      renderInventory();mostrarEditorCombo();productMessage('');
    }catch(error){productMessage(`Erro ao carregar produtos: ${error.message}`);}
  }
  $('refreshProducts').addEventListener('click',loadInventory);
  $('productShowInactive').addEventListener('change',renderInventory);
  $('productSearch').addEventListener('input',renderInventory);
  $('productImage').addEventListener('change',()=>previewProductImage($('productImage').value.trim()));
  $('productCancelEdit').addEventListener('click',resetProductForm);
  $('productPhoto').addEventListener('change',async()=>{
    const file=$('productPhoto').files?.[0];if(!file)return;
    if(file.size>3*1024*1024 || !['image/jpeg','image/png'].includes(file.type)){
      productMessage('Escolha JPG ou PNG com até 3 MB.');$('productPhoto').value='';return;
    }
    const body=new FormData();body.append('arquivo',file);
    $('productPhoto').disabled=true;productMessage('Enviando foto...');
    try{
      const response=await fetch('/admin/produtos/imagem',{method:'POST',headers:{Authorization:`Bearer ${token}`},body});
      let data={};try{data=await response.json();}catch{}
      if(!response.ok || !data.imagemUrl)throw new Error(data.detail||data.message||`HTTP ${response.status}`);
      $('productImage').value=data.imagemUrl;previewProductImage(data.imagemUrl);
      productMessage('Foto enviada! Agora clique em Salvar produto para vincular ao cadastro.');
    }catch(err){productMessage('Falha no envio da foto: '+err.message);}
    finally{$('productPhoto').disabled=false;}
  });
  $('productForm').addEventListener('submit',async e=>{
    e.preventDefault();
    const id=$('productForm').dataset.editId;
    const payload={nome:$('productName').value.trim(),descricao:$('productDescription').value.trim(),preco:Number($('productPrice').value),categoriaId:Number($('productCategory').value),alcoolico:$('productAlcohol').value==='true',ativo:$('productEnabled').checked,imagemUrl:$('productImage').value.trim()||null};
    if(isComboCategory()) {
      payload.comboItens=[...$('comboItems').querySelectorAll('.combo-component-row')].map(row=>({
        produtoId:Number(row.querySelector('.combo-part-select').value),
        quantidade:Number(row.querySelector('.combo-part-quantity').value)
      }));
      const ids=payload.comboItens.map(i=>i.produtoId);
      if(ids.length<2||new Set(ids).size!==ids.length||payload.comboItens.some(i=>
          !Number.isSafeInteger(i.produtoId)||i.produtoId<1||!Number.isSafeInteger(i.quantidade)||i.quantidade<1||i.quantidade>1000)) {
        productMessage('Informe pelo menos duas bebidas diferentes e quantidades de 1 a 1000.');return;
      }
    }
    if(!id) payload.estoque=isComboCategory()?0:Number($('productStock').value);
    if(!payload.nome||!payload.categoriaId||!Number.isFinite(payload.preco)||payload.preco<0||(!id&&(!Number.isInteger(payload.estoque)||payload.estoque<0))){productMessage('Revise os campos obrigatórios.');return;}
    $('productSave').disabled=true;
    try{
      await api(id?`/admin/produtos/${id}`:'/admin/produtos',{method:id?'PUT':'POST',body:JSON.stringify(payload)});
      resetProductForm();await loadInventory();productMessage(id?'Produto atualizado!':'Produto cadastrado!');
    }catch(err){productMessage(`Não foi possível salvar o produto: ${err.message}`);}
    finally{$('productSave').disabled=false;}
  });
  $('productList').addEventListener('click',async e=>{
    const edit=e.target.closest('[data-product-edit]');
    if(edit){
      const p=productsCache.find(p=>String(p.id)===edit.dataset.productEdit);if(!p)return;
      $('productForm').dataset.editId=p.id;
      $('productName').value=p.nome||'';$('productDescription').value=p.descricao||'';
      $('productPrice').value=Number(p.preco).toFixed(2);$('productCategory').value=String(p.categoria?.id||'');
      $('productAlcohol').value=p.alcoolico===false?'false':'true';$('productEnabled').checked=p.ativo!==false;
      $('productImage').value=p.imagemUrl||'';previewProductImage(p.imagemUrl||'');
      $('initialStockWrap').hidden=true;$('productStock').required=false;
      mostrarEditorCombo(p.comboItens||[]);
      $('productFormTitle').textContent=`Editando produto #${p.id}`;
      $('productSave').textContent='Salvar alterações';$('productCancelEdit').hidden=false;
      $('productEditor').open=true;$('productEditor').scrollIntoView({behavior:'smooth',block:'start'});
      productMessage(p.combo?'O estoque deste combo é calculado pelas bebidas escolhidas. Altere as quantidades na composição.':'Ao editar, o estoque não muda. Use os botões + e − na lista.');return;
    }
    const toggle=e.target.closest('[data-product-toggle]');
    if(toggle){
      const id=toggle.dataset.productToggle,p=productsCache.find(p=>String(p.id)===id);
      if(!p)return;
      const ativar=p.ativo===false;
      if(!confirm(`${ativar?'Reativar':'Desativar'} ${p.nome}? ${ativar?'Ele voltará ao catálogo.':'Ele desaparecerá da loja, mas ficará preservado no histórico.'}`))return;
      toggle.disabled=true;
      try{await api(`/admin/produtos/${id}/${ativar?'ativar':'desativar'}`,{method:'PATCH'});
        await loadInventory();productMessage(ativar?'Produto reativado!':'Produto desativado. Histórico preservado.');}
      catch(err){productMessage('Falha: '+err.message);toggle.disabled=false;}
      return;
    }
    const remove=e.target.closest('[data-product-delete]');
    if(remove){
      const id=remove.dataset.productDelete,p=productsCache.find(p=>String(p.id)===id);
      if(!p)return;
      if(!confirm(`Excluir DEFINITIVAMENTE "${p.nome}"? Só é permitido se nunca participou de um pedido. Essa ação não pode ser desfeita.`))return;
      remove.disabled=true;
      try{await api(`/admin/produtos/${id}`,{method:'DELETE'});
        if($('productForm').dataset.editId===String(id))resetProductForm();
        await loadInventory();productMessage('Produto excluído definitivamente (sem histórico vinculado).');}
      catch(err){productMessage(err.status===409?'Este produto já aparece em pedidos. Use Desativar para preservar o histórico.':'Não foi possível excluir: '+err.message);remove.disabled=false;}
      return;
    }
    const stock=e.target.closest('[data-product-stock]');if(!stock)return;
    const id=stock.dataset.productStock, p=productsCache.find(p=>String(p.id)===id);
    const field=$('productList').querySelector(`input[data-product-quantity="${id}"]`);
    const quantity=Number(field?.value), signed=quantity*Number(stock.dataset.sign);
    if(!Number.isSafeInteger(quantity)||quantity<=0){productMessage('Informe uma quantidade inteira maior que zero.');return;}
    if(signed<0 && !confirm(`Remover ${quantity} unidade(s) do estoque de ${p?.nome||'produto'}?`))return;
    stock.disabled=true;
    try{
      await api(`/admin/produtos/${id}/estoque`,{method:'PATCH',body:JSON.stringify({variacao:signed})});
      await loadInventory();productMessage('Estoque atualizado com segurança.');
    }catch(err){productMessage(`Falha no ajuste de estoque: ${err.message}`);stock.disabled=false;}
  });
  $('categoryForm').addEventListener('submit',async e=>{
    e.preventDefault();const name=$('categoryName').value.trim();if(!name)return;
    $('categorySave').disabled=true;
    try{const created=await api('/categorias',{method:'POST',body:JSON.stringify({nome:name})});
      $('categoryForm').reset();await loadInventory();$('productCategory').value=String(created.id);productMessage('Categoria cadastrada.');}
    catch(err){productMessage('Não foi possível criar a categoria: '+err.message);}
    finally{$('categorySave').disabled=false;}
  });

  if(token)refresh();
})();
