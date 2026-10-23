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
  const paymentLabels={DINHEIRO:'Dinheiro na entrega',CARTAO_ENTREGA:'Cartão na entrega',PIX:'Pix'};
  const paymentStatuses={PENDENTE_NA_ENTREGA:'A receber',AGUARDANDO_PIX:'Aguardando Pix',PAGO:'Pago',REEMBOLSO_PENDENTE:'Reembolso pendente',CANCELADO:'Cancelado'};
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
      const waitingPix = p.formaPagamento === 'PIX' && p.statusPagamento !== 'PAGO';
      const assignable=['CONFIRMADO','EM_PREPARO'].includes(p.status) && !!p.enderecoEntrega && !waitingPix;
      const selectOptions=motoboys.map(m=>`<option value="${safe(m.id)}" ${Number(p.entregadorId)===Number(m.id)?'selected':''}>${safe(m.nome)}</option>`).join('');
      const assignment=assignable ? `<div class="assign-row"><label for="assign-${safe(p.id)}">Motoboy</label><select id="assign-${safe(p.id)}" data-driver-select="${safe(p.id)}"><option value="">Selecione...</option>${selectOptions}</select><button class="secondary" data-assign="${safe(p.id)}" type="button">Atribuir</button></div>` : '';
      const needsPayment = ['DINHEIRO','CARTAO_ENTREGA'].includes(p.formaPagamento) &&
        p.statusPagamento==='PENDENTE_NA_ENTREGA' && p.status!=='CANCELADO';
      const receiveAction= needsPayment ? `<button type="button" class="secondary" data-receive="${safe(p.id)}">Confirmar recebimento</button>` : '';
      const paymentLabel=p.formaPagamento ? `<p><strong>Pagamento: ${safe(paymentLabels[p.formaPagamento]||p.formaPagamento)} — ${safe(paymentStatuses[p.statusPagamento]||p.statusPagamento||'')}</strong>${p.trocoPara!=null?` · Troco para ${money(p.trocoPara)}`:''}</p>` : '<p>Pagamento: pedido legado sem registro.</p>';
      const actionNext = !waitingPix && next && next!=='ENTREGUE' ? `<button data-id="${safe(p.id)}" data-status="${safe(next)}" type="button">Avançar para ${safe(next.replaceAll('_',' '))}</button>` : '';
      return `<article class="order"><div class="order-head"><div><h2>Pedido #${safe(p.id)}</h2><p>${safe((p.dataCriacao||'').replace('T',' ').slice(0,16))}</p></div><span class="status">${safe(p.status)}</span></div>
        <ul class="items">${(p.itens||[]).map(i=>`<li>${safe(i.quantidade)}× ${safe(i.produtoNome)} — ${money(i.precoUnitario)}</li>`).join('')}</ul>
        <div class="order-bottom"><div class="order-prices"><strong>${money(p.total)}</strong>${p.enderecoEntrega?`<p class="order-location">${safe(p.enderecoEntrega)}</p><p>Itens: ${money(p.subtotal)} · Frete: ${money(p.frete)}</p>`:'<p>Pedido anterior: sem endereço/frete</p>'}${paymentLabel}<p>Motoboy: ${safe(p.entregadorNome||'não atribuído')}</p>${p.status==='SAIU_PARA_ENTREGA'?'<p>A confirmação final é realizada na área do motoboy.</p>':''}</div><div class="actions">${receiveAction}${actionNext}${cancellable?`<button data-id="${safe(p.id)}" data-status="CANCELADO" class="secondary" type="button">Cancelar pedido</button>`:''}</div></div>${assignment}</article>`;
    }).join(''):'<div class="empty">Nenhum pedido nesta visualização.</div>';
  }
  async function refresh(){
    try{
      const list=await api('/admin/pedidos');$('dashboard').hidden=false;$('loginBox').hidden=true;await loadMotoboys();showOrders(Array.isArray(list)?list:[]);say('');await loadZones();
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
  if(token)refresh();
})();
