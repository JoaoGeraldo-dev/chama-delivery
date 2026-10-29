"use strict";
(() => {
  const $ = id => document.getElementById(id);
  const STORAGE_KEY = 'chama.admin.auth.v1';
  let token = '';
  try { token = sessionStorage.getItem(STORAGE_KEY) || ''; } catch (_) {}

  function logout(message = '') {
    token = '';
    try { sessionStorage.removeItem(STORAGE_KEY); } catch (_) {}
    $('passwordForm').reset();
    $('accountPanel').hidden = true;
    $('loginBox').hidden = false;
    $('loginError').textContent = message;
    $('passwordNotice').textContent = '';
  }

  async function request(path, options = {}, bearer = token) {
    const response = await fetch(path, {
      ...options,
      cache: 'no-store',
      headers: {
        Accept: 'application/json',
        ...(options.body ? {'Content-Type':'application/json'} : {}),
        ...(bearer ? {Authorization: `Bearer ${bearer}`} : {})
      }
    });
    const data = await response.json().catch(() => null);
    if (!response.ok) {
      const error = new Error(data?.detail || data?.message || `Erro HTTP ${response.status}`);
      error.status = response.status;
      throw error;
    }
    return data;
  }

  async function loadAccount() {
    const current = token;
    if (!current) return logout();
    try {
      const profile = await request('/usuarios/me', {}, current);
      if (current !== token) return;
      if (profile.role !== 'ADMIN') return logout('Esta conta não possui permissão ADMIN.');
      $('displayName').textContent = profile.nome || 'Administrador';
      $('displayEmail').textContent = profile.email || '';
      $('accountPanel').hidden = false;
      $('loginBox').hidden = true;
      $('loginError').textContent = '';
    } catch (err) {
      if (current !== token) return;
      logout([401,403].includes(err.status)
        ? 'Sessão expirada ou revogada. Entre novamente.'
        : 'Não foi possível validar seu acesso. Confira a conexão e tente novamente.');
    }
  }

  $('loginForm').addEventListener('submit', async event => {
    event.preventDefault();
    const button = $('loginForm').querySelector('button');
    button.disabled = true;
    $('loginError').textContent = '';
    try {
      const data = await request('/usuarios/login', {
        method: 'POST',
        body: JSON.stringify({email:$('email').value.trim(), senha:$('senha').value})
      }, '');
      if (data?.role !== 'ADMIN' || !data?.token) throw new Error('Conta sem permissão ADMIN.');
      token = data.token;
      try { sessionStorage.setItem(STORAGE_KEY, token); } catch (_) {}
      $('senha').value = '';
      await loadAccount();
    } catch (err) {
      $('loginError').textContent = err.message;
    } finally { button.disabled = false; }
  });

  $('passwordForm').addEventListener('submit', async event => {
    event.preventDefault();
    const oldPassword = $('currentPassword').value;
    const newPassword = $('newPassword').value;
    const confirmPassword = $('confirmPassword').value;
    const notice = $('passwordNotice');
    notice.textContent = '';
    notice.className = 'account-feedback';
    if (newPassword !== confirmPassword) {
      notice.textContent = 'As novas senhas não coincidem.';
      return;
    }
    if (newPassword.length < 12 || !/[\p{L}]/u.test(newPassword) || !/\d/u.test(newPassword)) {
      notice.textContent = 'Use 12 ou mais caracteres, com letras e números.';
      return;
    }
    if (new TextEncoder().encode(newPassword).length > 72) {
      notice.textContent = 'Senha muito longa (limite: 72 bytes).';
      return;
    }
    const button = $('changePasswordBtn');
    button.disabled = true;
    try {
      await request('/usuarios/me/senha', {
        method:'POST',
        body: JSON.stringify({senhaAtual:oldPassword, novaSenha:newPassword})
      });
      logout('Senha alterada! Entre novamente com a nova senha. As sessões anteriores foram encerradas.');
    } catch (err) {
      if ([401,403].includes(err.status)) return logout('Sessão expirada. Entre novamente.');
      notice.textContent = err.status === 400 ? 'Senha atual incorreta ou a nova senha não atende aos requisitos.'
        : 'Não foi possível salvar a senha. Tente novamente.';
    } finally { button.disabled = false; }
  });
  $('logoutBtn').addEventListener('click', () => logout('Sessão encerrada.'));
  if (token) loadAccount();
})();
