"use strict";
(() => {
  const $ = id => document.getElementById(id);
  const KEY = 'chama.admin.auth.v1';
  let token = '';
  try {token=sessionStorage.getItem(KEY)||'';} catch (_) {}
  function logout(message='') {
    token='';try{sessionStorage.removeItem(KEY);}catch(_){}
    $('accountBox').hidden=true;$('loginBox').hidden=false;
    $('passwordForm').reset();$('loginForm').reset();
    $('passwordStatus').textContent='';$('loginError').textContent=message;
  }
  async function api(path, options={}) {
    const response=await fetch(path,{...options,cache:'no-store',headers:{Accept:'application/json',
      ...(options.body?{'Content-Type':'application/json'}:{}),...(token?{Authorization:`Bearer ${token}`}:{})}});
    if(!response.ok){const error=new Error(response.status===401||response.status===403?'Acesso expirado. Entre novamente.':response.status===400?'Confira os dados e a senha atual.':`Erro HTTP ${response.status}`);error.status=response.status;throw error;}
    return response.status===204?null:response.json();
  }
  async function load() {
    if(!token)return logout();
    const current=token;
    try {
      const perfil=await api('/usuarios/me');
      if(token!==current)return;
      if(perfil.role!=='ADMIN'){logout('Esta conta não tem acesso administrativo.');return;}
      $('profileName').textContent=perfil.nome;
      $('profileEmail').textContent=perfil.email;
      $('accountBox').hidden=false;$('loginBox').hidden=true;
    }catch(e){if(token===current)logout(e.message);}
  }
  $('loginForm').addEventListener('submit',async event=>{
    event.preventDefault();const button=$('loginForm').querySelector('button');button.disabled=true;
    $('loginError').textContent='';
    try {
      const data=await api('/usuarios/login',{method:'POST',body:JSON.stringify({email:$('email').value.trim(),senha:$('senha').value})});
      if(data.role!=='ADMIN'||!data.token) throw new Error('Esta conta não tem permissão ADMIN.');
      token=data.token;try{sessionStorage.setItem(KEY,token);}catch(_){}
      $('senha').value='';await load();
    }catch(e){$('loginError').textContent=e.message;}
    finally{button.disabled=false;}
  });
  $('passwordForm').addEventListener('submit',async event=>{
    event.preventDefault();
    const atual=$('currentPassword').value,nova=$('newPassword').value,confirmacao=$('confirmPassword').value;
    const status=$('passwordStatus');status.className='account-msg error';
    if(nova!==confirmacao){status.textContent='As novas senhas não coincidem.';return;}
    if(nova.length<12||nova.length>128||!/[\p{L}]/u.test(nova)||!/\d/.test(nova)){
      status.textContent='A nova senha precisa de 12 a 128 caracteres, com letras e números.';return;
    }
    const button=$('savePassword');button.disabled=true;
    try {
      await api('/usuarios/me/senha',{method:'POST',body:JSON.stringify({senhaAtual:atual,novaSenha:nova})});
      logout('Senha atualizada! Entre novamente com a senha nova.');
    }catch(e){
      if(e.status===401||e.status===403)logout('Sua sessão expirou. Entre novamente.');
      else status.textContent=e.message;
    }finally{button.disabled=false;}
  });
  $('logoutBtn').addEventListener('click',()=>logout('Sessão encerrada.'));
  if(token)load();
})();
