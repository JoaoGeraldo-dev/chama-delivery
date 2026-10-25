"use strict";
(() => {
  const $ = id => document.getElementById(id);
  const KEY = 'chama.admin.auth.v1';
  let token = '';
  try { token = sessionStorage.getItem(KEY) || ''; } catch (_) {}
  const showLogin = (message = '') => {
    token = '';
    try { sessionStorage.removeItem(KEY); } catch (_) {}
    $('dashboard').hidden = true;
    $('loginBox').hidden = false;
    $('loginError').textContent = message;
  };
  async function get(path, bearer) {
    const r = await fetch(path, {cache:'no-store', headers: {Accept:'application/json',Authorization:`Bearer ${bearer}`}});
    if (r.status === 401 || r.status === 403) { const e = new Error('Sessão expirada ou sem permissão ADMIN.'); e.auth = true; throw e; }
    if (!r.ok) throw new Error(`HTTP ${r.status}`);
    return r.json();
  }
  const metrics = [
    ['metricOrders','/admin/pedidos',data => Array.isArray(data) ? data.filter(p=>p.status==='PENDENTE').length : '—'],
    ['metricProducts','/admin/produtos',data => Array.isArray(data) ? data.length : '—'],
    ['metricDrivers','/admin/motoboys',data => Array.isArray(data) ? data.length : '—'],
    ['metricZones','/admin/entrega/zonas',data => Array.isArray(data) ? data.filter(z=>z.ativo).length : '—']
  ];
  async function loadDashboard() {
    const current = token;
    if (!current) return showLogin();
    try {
      // A sessão só abre após o endpoint protegido confirmar a autorização.
      const pedidos = await get('/admin/pedidos', current);
      if (token !== current) return;
      $('loginBox').hidden = true; $('dashboard').hidden = false;
      $('metricOrders').textContent = Array.isArray(pedidos) ? pedidos.filter(p=>p.status==='PENDENTE').length : '—';
      const results = await Promise.allSettled(metrics.slice(1).map(async ([id,url,compute]) => [id,compute(await get(url,current))]));
      if (token !== current) return;
      let failed = 0;
      for (const result of results) {
        if (result.status==='fulfilled') $(result.value[0]).textContent = result.value[1];
        else failed++;
      }
      $('dashboardNotice').textContent = failed ? 'Alguns indicadores não carregaram. Você ainda pode acessar os módulos.' : '';
    } catch (err) {
      if (token !== current) return;
      if (err.auth) showLogin('Acesso ADMIN não autorizado. Entre novamente.');
      else showLogin('Não foi possível verificar o acesso. Confirme se o Spring Boot está rodando e tente novamente.');
    }
  }
  $('loginForm').addEventListener('submit',async event=>{
    event.preventDefault(); $('loginError').textContent='';
    const button=$('loginForm').querySelector('button');button.disabled=true;
    try {
      const response=await fetch('/usuarios/login',{method:'POST',headers:{'Content-Type':'application/json','Accept':'application/json'},body:JSON.stringify({email:$('email').value.trim(),senha:$('senha').value})});
      const data=await response.json().catch(()=>({}));
      if (!response.ok) throw new Error('E-mail ou senha inválidos.');
      if (data.role!=='ADMIN' || !data.token) throw new Error('Esta conta não tem permissão ADMIN.');
      token=data.token; try { sessionStorage.setItem(KEY,token); } catch (_) {}
      $('senha').value=''; await loadDashboard();
    }catch(err){$('loginError').textContent=err.message;}finally{button.disabled=false;}
  });
  $('logoutBtn').addEventListener('click',()=>showLogin('Sessão encerrada.'));
  if (token) loadDashboard();
})();