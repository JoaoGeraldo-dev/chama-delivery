"use strict";
(() => {
  const $ = id => document.getElementById(id);
  const safe = s => String(s??'').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  let token = '';
  const key = 'chama.entregador.auth.v1';
  try { token = sessionStorage.getItem(key)||''; } catch {}
  function logout(message='') { token='';try{sessionStorage.removeItem(key);}catch{}$('dashboard').hidden=true;$('loginBox').hidden=false;$('loginError').textContent=message; }
  async function api(path,options={}) {
    const resp = await fetch(path,{...options,headers:{Accept:'application/json',...(options.body?{'Content-Type':'application/json'}:{}),...(token?{Authorization:`Bearer ${token}`}:{})}});
    const txt = await resp.text();let data=null;try{data=txt?JSON.parse(txt):null;}catch{}
    if(!resp.ok){const e = new Error(data?.detail||data?.message||`HTTP ${resp.status}`);e.status=resp.status;throw e;}
    return data;
  }
  function show(list){
    const active = list.filter(p=>p.status!=='CANCELADO');
    $('deliveries').innerHTML=active.length?active.map(p=>{
      const address=p.enderecoEntrega||'';
      // Links criados apenas a partir do endereço retornado pela API; nunca inserir HTML não escapado.
      const route=address.split(' | Referência:')[0].replace(/\s+\|\s+/g, ', ');
      const maps=`https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(route)}`;
      const waze=`https://waze.com/ul?q=${encodeURIComponent(route)}&navigate=yes`;
      const canComplete=p.status==='SAIU_PARA_ENTREGA';
      const alcohol=!!p.contemAlcool;
      return `<article class="delivery"><div class="delivery-head"><h2>Pedido #${safe(p.id)}</h2><span class="status">${safe(p.status.replaceAll('_',' '))}</span></div>
        <p>${(p.itens||[]).map(i=>`${safe(i.quantidade)}× ${safe(i.produtoNome)}`).join(' · ')}</p>
        <p class="address"><strong>Endereço:</strong> ${safe(address)}</p>
        ${address?`<div class="map-links"><a href="${maps}" target="_blank" rel="noopener noreferrer">Abrir Google Maps ↗</a><a href="${waze}" class="secondary" target="_blank" rel="noopener noreferrer">Abrir Waze ↗</a></div>`:''}
        ${canComplete?`${alcohol?`<label class="check"><input type="checkbox" data-confirm-age="${safe(p.id)}"> Conferi pessoalmente documento e maioridade do destinatário (obrigatório para bebidas alcoólicas).</label>`:''}${['DINHEIRO','CARTAO_ENTREGA'].includes(p.formaPagamento)&&p.statusPagamento==='PENDENTE_NA_ENTREGA'?`<label class="check"><input type="checkbox" data-received="${safe(p.id)}"> Recebi ${p.formaPagamento==='DINHEIRO'?'o dinheiro':'o pagamento pela maquininha'} (obrigatório para finalizar).</label>`:''}<p>Pagamento: ${safe(p.formaPagamento||'pedido antigo')} — ${safe(p.statusPagamento||'não registrado')}</p><button data-delivered="${safe(p.id)}" type="button">Confirmar entrega</button>`:(p.status==='ENTREGUE'?'<p>Entrega concluída.</p>':'<p>Aguardando liberação pelo ADMIN.</p>')}</article>`;
    }).join(''):'<div class="empty">Nenhuma entrega atribuída.</div>';
  }
  async function refresh() {
    try{const items=await api('/entregador/pedidos');$('loginBox').hidden=true;$('dashboard').hidden=false;show(items||[]);$('notice').textContent='';}
    catch(e){if([401,403].includes(e.status))logout('Sessão expirada ou sem permissão de entregador.');else $('notice').textContent=`Erro ao carregar entregas: ${e.message}`;}
  }
  $('loginForm').addEventListener('submit',async e=>{
    e.preventDefault();$('loginError').textContent='';
    try {const data=await api('/usuarios/login',{method:'POST',body:JSON.stringify({email:$('email').value.trim(),senha:$('senha').value})});
      if(data.role!=='ENTREGADOR'||!data.token)throw new Error('Somente motoboys cadastrados pelo ADMIN podem entrar.');
      token=data.token;try{sessionStorage.setItem(key,token);}catch{}$('senha').value='';await refresh();
    }catch(err){$('loginError').textContent=err.message;}
  });
  $('refresh').addEventListener('click',refresh);
  $('logout').addEventListener('click',()=>logout('Sessão encerrada.'));
  $('deliveries').addEventListener('click',async e=>{
    const btn=e.target.closest('[data-delivered]');if(!btn)return;
    const id=btn.dataset.delivered;
    const checkbox=document.querySelector(`input[data-confirm-age="${CSS.escape(id)}"]`);
    const recebido=document.querySelector(`input[data-received="${CSS.escape(id)}"]`);
    if(recebido&&!recebido.checked){$('notice').textContent='Marque o recebimento do pagamento antes de concluir.';return;}
    if(!confirm(`Confirmar entrega do pedido #${id}?`))return;
    btn.disabled=true;
    try{await api(`/entregador/pedidos/${id}/confirmar-entrega`,{method:'POST',body:JSON.stringify({documentoEIdadeConferidos:!!checkbox?.checked,pagamentoRecebido:!!recebido?.checked})});await refresh();}
    catch(err){$('notice').textContent=`Não foi possível confirmar o pedido #${id}: ${err.message}`;btn.disabled=false;}
  });
  if(token)refresh();
})();
