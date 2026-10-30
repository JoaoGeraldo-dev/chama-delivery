"use strict";
(() => {
  const $ = id => document.getElementById(id);
  const token=new URLSearchParams(window.location.search).get('token');
  if(token){$('requestPanel').hidden=true;$('resetPanel').hidden=false;history.replaceState({},'',location.pathname);}
  async function enviar(url,body) {
    const response=await fetch(url,{method:'POST',cache:'no-store',headers:{'Content-Type':'application/json'},body:JSON.stringify(body)});
    if(response.status===503)throw new Error('Recuperação por e-mail indisponível neste momento. Fale com o responsável.');
    if(!response.ok)throw new Error(response.status===400?'Dados inválidos ou link expirado.':`Erro HTTP ${response.status}`);
  }
  $('requestForm').addEventListener('submit',async e=>{
    e.preventDefault();const btn=$('requestForm').querySelector('button');btn.disabled=true;
    try{await enviar('/usuarios/recuperacao/solicitar',{email:$('recoveryEmail').value.trim()});
      $('requestMsg').textContent='Se existir uma conta ADMIN com este e-mail, confira sua caixa de entrada e spam.';}
    catch(err){$('requestMsg').textContent=err.message;}
    finally{btn.disabled=false;}
  });
  $('resetForm').addEventListener('submit',async e=>{
    e.preventDefault();const senha=$('resetNew').value,confirmar=$('resetConfirm').value;
    if(senha!==confirmar){$('resetMsg').textContent='As senhas não coincidem.';return;}
    const btn=$('resetForm').querySelector('button');btn.disabled=true;
    try{await enviar('/usuarios/recuperacao/redefinir',{token,novaSenha:senha});
      $('resetForm').reset();$('resetMsg').textContent='Senha alterada! Volte ao painel ADMIN e entre novamente.';
      history.replaceState({},'',location.pathname);}
    catch(err){$('resetMsg').textContent=err.message;}
    finally{btn.disabled=false;}
  });
})();
