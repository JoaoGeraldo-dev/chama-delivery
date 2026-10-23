/* Chama Delivery V07.5: one visual preference shared by store, ADMIN and motoboy. */
"use strict";
(() => {
  const KEY = "chama.theme.v1";
  const toggle = document.getElementById("themeToggle");
  if (!toggle) return;
  function apply(theme, save) {
    const light = theme === "light";
    document.documentElement.dataset.theme = light ? "light" : "dark";
    toggle.setAttribute("aria-checked", String(light));
    toggle.setAttribute("aria-label", light ? "Ativar tema escuro" : "Ativar tema claro");
    toggle.title = light ? "Mudar para tema escuro" : "Mudar para tema claro";
    const symbol = toggle.querySelector(".panel-theme-symbol");
    if (symbol) symbol.textContent = light ? "☾" : "☀";
    document.querySelector('meta[name="theme-color"]')?.setAttribute("content",light ? "#ffffff" : "#000000");
    if (save) { try { localStorage.setItem(KEY, light ? "light" : "dark"); } catch (_) {} }
  }
  apply(document.documentElement.dataset.theme === "light" ? "light" : "dark", false);
  toggle.addEventListener("click", () => apply(document.documentElement.dataset.theme === "light" ? "dark" : "light", true));
  window.addEventListener("storage", e => { if (e.key === KEY) apply(e.newValue === "light" ? "light" : "dark", false); });
})();
