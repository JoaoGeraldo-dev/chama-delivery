# Chama Delivery

Projeto Java + Spring Boot + MySQL de adega 100% delivery com interface cliente e primeira versão do painel ADMIN.

**Versão de validação V09.6.3 — não receber pedidos ou pagamentos reais antes de homologar.**

Comece por **`LEIA_PRIMEIRO_V09_6_3_CANDIDATO.md`**: explica testes locais, CI com MySQL descartável, publicação pela branch `validacao-v0963` e os bloqueadores comerciais.


## Integração Mercado Pago V09.6 (homologação)

A integração do Checkout Pro está implementada **em código**, mas não foi homologada em contas reais e está desabilitada no Render por padrão. Leia `MERCADO_PAGO_V09_6_GUIA.md` e `TESTAR_V09_6_MERCADO_PAGO.md` antes de publicar. Não inclua `MP_ACCESS_TOKEN` ou `MP_WEBHOOK_SECRET` no GitHub.
