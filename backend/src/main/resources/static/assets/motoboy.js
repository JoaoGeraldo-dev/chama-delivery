"use strict";
(() => {
  const $ = id => document.getElementById(id);
  const safe = s => String(s??'').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  const reais = value => {
    if (value === null || value === undefined || value === '') return 'Não informado';
    const amount = Number(value);
    return Number.isFinite(amount) && amount >= 0
      ? new Intl.NumberFormat('pt-BR',{style:'currency',currency:'BRL'}).format(amount)
      : 'Não informado';
  };
  function detalheFinanceiro(p) {
    const meio = p.formaPagamento;
    const situacao = p.statusPagamento;
    const pago = situacao === 'PAGO';
    const totalValido = p.total !== null && p.total !== undefined && p.total !== '' &&
      Number.isFinite(Number(p.total)) && Number(p.total) >= 0;
    const total = reais(p.total);
    const subtotal = reais(p.subtotal);
    const frete = reais(p.frete);
    let titulo = 'Pagamento não registrado';
    let orientacao = 'Consulte o ADMIN antes de cobrar este pedido antigo.';
    let situacaoTexto = 'A confirmar';
    let destaque = '';
    let detalhes = '';
    let className = 'payment-warning';

    if (situacao === 'REEMBOLSO_PENDENTE' || situacao === 'CANCELADO') {
      titulo = situacao === 'REEMBOLSO_PENDENTE' ? 'Reembolso pendente' : 'Pagamento cancelado';
      orientacao = 'NÃO COBRAR. Consulte o ADMIN sobre este pedido.';
      situacaoTexto = titulo;
    } else if (pago) {
      titulo = 'Pagamento já recebido';
      orientacao = 'NÃO COBRAR novamente. Confira o pedido antes da entrega.';
      situacaoTexto = 'PAGO';
      className = 'payment-paid';
    } else if (meio === 'DINHEIRO' && situacao === 'PENDENTE_NA_ENTREGA') {
      titulo = 'Receber em dinheiro';
      orientacao = 'Confira o valor recebido e entregue o troco, se necessário.';
      situacaoTexto = 'A RECEBER';
      destaque = `<div class="charge-amount"><span>Valor a receber</span><strong>${safe(total)}</strong></div>`;
      const trocoPara = Number(p.trocoPara);
      if (p.trocoPara !== null && p.trocoPara !== undefined && p.trocoPara !== '' &&
          Number.isFinite(trocoPara) && trocoPara >= 0 && totalValido && trocoPara >= Number(p.total)) {
        // Centavos inteiros evitam erro de ponto flutuante no troco exibido.
        const troco = (Math.round(trocoPara*100) - Math.round(Number(p.total)*100))/100;
        detalhes = `<div class="change-info"><span>Cliente pediu troco para <strong>${safe(reais(trocoPara))}</strong></span>`+
          `<strong>Troco a devolver: ${safe(reais(troco))}</strong></div>`;
      } else {
        detalhes = '<p class="change-hint">Troco não solicitado no pedido.</p>';
      }
    } else if (meio === 'CARTAO_ENTREGA' && situacao === 'PENDENTE_NA_ENTREGA') {
      titulo = 'Cartão na entrega';
      orientacao = 'Cobrar na maquininha. Confirme a aprovação antes de concluir a entrega.';
      situacaoTexto = 'A RECEBER';
      destaque = `<div class="charge-amount"><span>Cobrar na maquininha</span><strong>${safe(total)}</strong></div>`;
    } else if (meio === 'PIX' && situacao === 'AGUARDANDO_PIX') {
      titulo = 'Pix aguardando confirmação';
      orientacao = 'NÃO COBRAR na entrega. Aguarde a confirmação do pagamento pelo sistema.';
      situacaoTexto = 'AGUARDANDO PIX';
    } else if (meio === 'MERCADO_PAGO' || meio === 'MERCADO_PAGO_PIX') {
      titulo = 'Pagamento online aguardando confirmação';
      orientacao = 'NÃO COBRAR na entrega. Aguarde o ADMIN verificar o pagamento online.';
      situacaoTexto = 'AGUARDANDO PAGAMENTO';
    } else if (meio === 'PIX') {
      titulo = 'Pix com status não confirmado';
      orientacao = 'NÃO COBRAR. Consulte o ADMIN antes de finalizar.';
      situacaoTexto = safe(situacao || 'A confirmar');
    }
    const meioLabel = {DINHEIRO:'Dinheiro', CARTAO_ENTREGA:'Cartão na entrega', PIX:'Pix Sandbox', MERCADO_PAGO:'Mercado Pago', MERCADO_PAGO_PIX:'Pix Mercado Pago (teste)'}[meio] || 'Não registrado';
    return `<section class="payment-panel ${className}" aria-label="Valores e pagamento do pedido">
      <div class="payment-panel-heading"><strong>Valores da entrega</strong><span class="payment-state">${safe(situacaoTexto)}</span></div>
      <div class="payment-line"><span>Produtos (subtotal)</span><span>${safe(subtotal)}</span></div>
      <div class="payment-line"><span>Frete</span><span>${safe(frete)}</span></div>
      <div class="payment-line payment-total"><strong>Total do pedido</strong><strong>${safe(total)}</strong></div>
      <div class="payment-method"><span>Forma de pagamento</span><strong>${safe(meioLabel)}</strong></div>
      <p class="payment-title">${safe(titulo)}</p>${destaque}${detalhes}
      <p class="payment-guidance">${safe(orientacao)}</p>
    </section>`;
  }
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
        ${detalheFinanceiro(p)}
        ${address?`<div class="map-links"><a href="${maps}" target="_blank" rel="noopener noreferrer">Abrir Google Maps ↗</a><a href="${waze}" class="secondary" target="_blank" rel="noopener noreferrer">Abrir Waze ↗</a></div>`:''}
        ${canComplete?`${alcohol?`<label class="check"><input type="checkbox" data-confirm-age="${safe(p.id)}"> Conferi pessoalmente documento e maioridade do destinatário (obrigatório para bebidas alcoólicas).</label>`:''}${['DINHEIRO','CARTAO_ENTREGA'].includes(p.formaPagamento)&&p.statusPagamento==='PENDENTE_NA_ENTREGA'?`<label class="check"><input type="checkbox" data-received="${safe(p.id)}"> Recebi ${p.formaPagamento==='DINHEIRO'?'o dinheiro':'o pagamento pela maquininha'} (obrigatório para finalizar).</label>`:''}<button data-delivered="${safe(p.id)}" type="button">Confirmar entrega</button>`:(p.status==='ENTREGUE'?'<p>Entrega concluída.</p>':'<p>Aguardando liberação pelo ADMIN.</p>')}</article>`;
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
