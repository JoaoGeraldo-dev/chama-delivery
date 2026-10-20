'use strict';
(() => {
  const $ = id => document.getElementById(id);
  const money = n => new Intl.NumberFormat('pt-BR',{style:'currency',currency:'BRL'}).format(Number(n)||0);
  const safe = s => String(s??'').replace(/[&<>"']/g, c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  const statuses = ['PENDENTE','CONFIRMADO','EM_PREPARO','SAIU_PARA_ENTREGA','ENTREGUE','CANCELADO'];
  let token = '';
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
  const nextStatus = s=>({PENDENTE:'CONFIRMADO',CONFIRMADO:'EM_PREPARO',EM_PREPARO:'SAIU_PARA_ENTREGA',SAIU_PARA_ENTREGA:'ENTREGUE'})[s]||null;
  function showOrders(list){
    $('totalOrders').textContent = list.length;
    $('pendingOrders').textContent = list.filter(p=>p.status==='PENDENTE').length;
    $('activeOrders').textContent = list.filter(p=>!['PENDENTE','CANCELADO','ENTREGUE'].includes(p.status)).length;
    $('orders').innerHTML=list.length?list.map(p=>{
      const next=nextStatus(p.status);
      const cancellable=!['CANCELADO','ENTREGUE'].includes(p.status);
      return `<article class="order"><div class="order-head"><div><h2>Pedido #${safe(p.id)}</h2><p>${safe((p.dataCriacao||'').replace('T',' ').slice(0,16))}</p></div><span class="status">${safe(p.status)}</span></div><ul class="items">${(p.itens||[]).map(i=>`<li>${safe(i.quantidade)}× ${safe(i.produtoNome)} — ${money(i.precoUnitario)}</li>`).join('')}</ul><div class="order-bottom"><strong>${money(p.total)}</strong><div class="actions">${next?`<button data-id="${safe(p.id)}" data-status="${safe(next)}" type="button">Avançar para ${safe(next.replaceAll('_',' '))}</button>`:''}${cancellable?`<button data-id="${safe(p.id)}" data-status="CANCELADO" class="secondary" type="button">Cancelar pedido</button>`:''}</div></div></article>`;
    }).join(''):'<div class="empty">Nenhum pedido encontrado.</div>';
  }
  async function refresh(){
    try{
      const list=await api('/admin/pedidos');$('dashboard').hidden=false;$('loginBox').hidden=true;showOrders(Array.isArray(list)?list:[]);say('');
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
  $('logoutBtn').addEventListener('click',()=>logout('Sessão encerrada.'));
  $('orders').addEventListener('click',async e=>{
    const btn=e.target.closest('[data-status]');if(!btn)return;
    const id=btn.dataset.id, status=btn.dataset.status;
    if(!confirm(`Confirmar ${status.replaceAll('_',' ')} para pedido #${id}?`))return;
    btn.disabled=true;
    try {await api(`/admin/pedidos/${id}/status`,{method:'PATCH',body:JSON.stringify({status})}); await refresh();}
    catch(error){say(`Falha ao alterar pedido #${id}: ${error.message}`);btn.disabled=false;}
  });
  if(token)refresh();
})();
