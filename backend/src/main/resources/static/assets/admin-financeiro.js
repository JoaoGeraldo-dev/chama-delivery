"use strict";
(() => {
  const $ = id => document.getElementById(id);
  const KEY = 'chama.admin.auth.v1';
  let token = '';
  let products = [];
  try { token = sessionStorage.getItem(KEY) || ''; } catch (_) {}
  const money = value => value == null ? '—' : new Intl.NumberFormat('pt-BR', {style:'currency', currency:'BRL'}).format(Number(value));
  const monthLabel = iso => new Date(`${iso}-15T12:00:00`).toLocaleDateString('pt-BR',{month:'short',year:'2-digit'});
  const showNotice = msg => { $('financeNotice').textContent = msg; };
  const showLogin = (msg = '') => {
    token = ''; try { sessionStorage.removeItem(KEY); } catch (_) {}
    $('loginBox').hidden = false; $('dashboard').hidden = true; $('loginError').textContent = msg;
  };
  async function request(path, options = {}) {
    const headers = {Accept:'application/json',Authorization:`Bearer ${token}`};
    if (options.body) headers['Content-Type'] = 'application/json';
    const r = await fetch(path,{cache:'no-store',...options,headers});
    if (r.status === 401 || r.status === 403) {
      showLogin('Sua sessão expirou ou não possui permissão ADMIN.');
      throw new Error('Acesso ADMIN não autorizado.');
    }
    const json = await r.json().catch(()=>null);
    if (!r.ok) throw new Error(json?.detail || json?.message || `Erro HTTP ${r.status}`);
    return json;
  }
  function optionRows(id) {
    const select = $(id), previous = select.value;
    select.replaceChildren();
    const first = document.createElement('option'); first.value=''; first.textContent='Selecione um produto'; select.append(first);
    for (const p of products) {
      const option=document.createElement('option'); option.value=String(p.id);
      option.textContent=`${p.nome} · ${p.estoque} un. · custo: ${money(p.custoUnitario)}`;
      select.append(option);
    }
    if ([...select.options].some(o=>o.value===previous)) select.value=previous;
  }
  async function loadProducts() {
    products=await request('/admin/financeiro/produtos');
    optionRows('purchaseProduct'); optionRows('costProduct');
  }
  function create(tag,className='',text='') {
    const e=document.createElement(tag); if (className) e.className=className; e.textContent=text; return e;
  }
  function drawSeries(series) {
    const chart=$('financeChart'); chart.replaceChildren();
    const max=Math.max(1,...series.flatMap(s=>[Number(s.recebido), Number(s.gastoEstoque)]));
    for (const s of series) {
      const col=create('div','finance-chart-month');
      const bars=create('div','finance-bars');
      for (const [kind,value,legend] of [['sales',s.recebido,'Recebimentos'],['purchases',s.gastoEstoque,'Compras de estoque']]) {
        const amount=Number(value); const bar=create('div',`finance-bar ${kind}${amount===0?' bar-empty':''}`);
        bar.style.height=`${Math.max(0, Math.min(100, amount/max*100))}%`;
        bar.title=`${monthLabel(s.mes)}: ${legend} ${money(value)}`;
        bars.append(bar);
      }
      col.append(bars,create('small','',monthLabel(s.mes))); chart.append(col);
    }
    chart.setAttribute('aria-label',series.map(s=>`${monthLabel(s.mes)}: recebido ${money(s.recebido)}, compras ${money(s.gastoEstoque)}`).join('; '));
  }
  function drawComposition(s) {
    const container=$('financeComposition');container.replaceChildren();
    const values=[['sales','Vendas de produtos',s.vendasProdutos],['cost','Custo das mercadorias vendidas',s.custoVendido],['profit','Lucro bruto estimado',s.lucroBruto]];
    const scale=Math.max(1,...values.map(row=>Math.abs(Number(row[2])||0)));
    for (const [key,label,value] of values) {
      const row=create('div','finance-comp-row');const headline=create('div');
      headline.append(create('span','',label),create('strong','',money(value)));
      const track=create('div','finance-track');const fill=create('div',`finance-fill ${key}`);
      fill.style.width=`${Math.min(100,Math.abs(Number(value)||0)/scale*100)}%`;
      track.append(fill);row.append(headline,track);container.append(row);
    }
  }
  function showPurchases(rows) {
    const tbody=$('purchaseRows');tbody.replaceChildren();
    if (!rows.length) {const tr=create('tr'),td=create('td','','Nenhuma compra registrada neste mês.');td.colSpan=5;tr.append(td);tbody.append(tr);return;}
    for (const row of rows) {
      const tr=create('tr');
      for (const cell of [new Date(row.dataCompra).toLocaleDateString('pt-BR'),row.produtoNome,String(row.quantidade),money(row.custoUnitario),money(row.total)])
        tr.append(create('td','',cell));
      tbody.append(tr);
    }
  }
  async function loadSummary() {
    const response=await request(`/admin/financeiro/resumo?mes=${encodeURIComponent($('financeMonth').value)}`);
    const now=response.atual;
    $('kpiReceived').textContent=money(now.recebido);
    $('kpiSales').textContent=money(now.vendasProdutos);
    $('kpiPurchases').textContent=money(now.gastoEstoque);
    $('kpiProfit').textContent=now.custosIncompletos?'Custo pendente':money(now.lucroBruto);
    drawSeries(response.ultimosSeisMeses);drawComposition(now);showPurchases(response.comprasDoMes);
    showNotice(now.custosIncompletos ? 'Há vendas pagas sem custo histórico registrado. O lucro bruto deste mês não pode ser calculado com segurança.' : `Mês ${now.mes}: ${now.pedidosPagos} pedido(s) pago(s). As vendas pendentes não entram no faturamento.`);
  }
  async function load() {
    if (!token) return showLogin();
    try {
      await Promise.all([loadProducts(),loadSummary()]);
      $('loginBox').hidden=true;$('dashboard').hidden=false;
    } catch (err) { if (token) {showNotice(err.message);$('dashboard').hidden=false;$('loginBox').hidden=true;} }
  }
  $('loginForm').addEventListener('submit',async e=>{
    e.preventDefault();const button=$('loginForm').querySelector('button'); button.disabled=true;$('loginError').textContent='';
    try {
      const r=await fetch('/usuarios/login',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({email:$('email').value.trim(),senha:$('senha').value})});
      const data=await r.json().catch(()=>({}));
      if (!r.ok || data.role!=='ADMIN' || !data.token) throw new Error('Conta ADMIN inválida.');
      token=data.token;sessionStorage.setItem(KEY,token);$('senha').value='';await load();
    } catch (err) {$('loginError').textContent=err.message;} finally{button.disabled=false;}
  });
  const today=new Date();
  $('financeMonth').value=`${today.getFullYear()}-${String(today.getMonth()+1).padStart(2,'0')}`;
  $('financeMonth').addEventListener('change',()=>loadSummary().catch(err=>showNotice(err.message)));
  $('reloadFinance').addEventListener('click',()=>load().catch(err=>showNotice(err.message)));
  $('logoutBtn').addEventListener('click',()=>showLogin('Sessão encerrada.'));
  $('costProduct').addEventListener('change',()=>{
    const p=products.find(p=>String(p.id)===$('costProduct').value);
    $('initialCost').value=p?.custoUnitario ?? '';
  });
  $('financePurchaseForm').addEventListener('submit',async e=>{
    e.preventDefault();const button=$('purchaseSave');button.disabled=true;
    try {
      const id=Number($('purchaseProduct').value),quantidade=Number($('purchaseQty').value);
      const custoUnitario=$('purchaseUnitCost').value;
      if (!id || !Number.isInteger(quantidade) || quantidade<=0) throw new Error('Informe produto e quantidade válidos.');
      await request('/admin/financeiro/compras',{method:'POST',body:JSON.stringify({produtoId:id,quantidade,custoUnitario})});
      $('purchaseQty').value='';$('purchaseUnitCost').value='';
      await loadProducts();await loadSummary();showNotice('Compra registrada! Estoque atualizado e gasto incluído no relatório.');
    } catch(err) {showNotice(err.message);}finally {button.disabled=false;}
  });
  $('financeCostForm').addEventListener('submit',async e=>{
    e.preventDefault();const button=$('costSave');button.disabled=true;
    try {
      const id=Number($('costProduct').value);if (!id) throw new Error('Selecione um produto.');
      await request(`/admin/financeiro/produtos/${id}/custo`,{method:'PUT',body:JSON.stringify({custoUnitario:$('initialCost').value})});
      await loadProducts();showNotice('Custo médio registrado para as próximas vendas. Nenhuma compra fictícia foi criada.');
    }catch(err){showNotice(err.message);}finally{button.disabled=false;}
  });
  load();
})();
