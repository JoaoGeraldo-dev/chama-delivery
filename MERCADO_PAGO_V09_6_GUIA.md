# Chama Delivery V09.6 — Integração Mercado Pago (Checkout Pro)

**STATUS: código implementado, ainda NÃO homologado em ambiente real. NÃO É autorização para lançamento comercial.**

## O que foi adicionado

- Checkout Pro hospedado do Mercado Pago para Pix e cartão (o Chama Delivery nunca recebe números de cartão).
- Criação da preferência `POST /checkout/preferences` com total validado no backend (produtos + frete), `external_reference=CHAMA-MP-{id}` e link HTTPS.
- Identificador de checkout reutilizável por usuário: evita pedidos e descontos duplicados em retries.
- `POST /webhooks/mercadopago`, com HMAC SHA-256 (`x-signature` e `x-request-id`), validação do identificador e consulta autenticada em `/v1/payments/{id}`.
- Só altera pedido para `PAGO` quando o provedor informa `approved` E confere referência, ID, moeda BRL, valor, vendedor quando configurado, e modo de produção.
- Botões “Verificar pagamento” no CLIENTE e ADMIN consultam `/v1/payments/search` para conciliar casos sem webhook, especialmente em testes.
- “Retomar pagamento” de pedido pendente, sem criar outro pedido.
- Bloqueio de avanço/entrega de pedido Mercado Pago não pago.
- Cancelamento exige reembolso pendente quando já existe pagamento, e o ADMIN dispõe de operação **explícita** de reembolso integral com `X-Idempotency-Key`.
- Proteção de ativação de produção por duas configurações intencionais.

## Como configurar no Render (SEM colar credenciais no chat, arquivos ZIP ou GitHub)

1. Faça backup do MySQL da Aiven e de seu projeto. Teste no IntelliJ primeiro.
2. Em https://www.mercadopago.com.br/developers/pt , crie/abra sua aplicação **Checkout Pro** e obtenha o Access Token de **TESTE**.
3. Na seção Webhooks da mesma aplicação, configure o tópico **Pagamentos** e copie a **chave secreta do webhook**, diferente do Access Token. URL HTTPS de notificação:

   `https://chama-delivery-teste.onrender.com/webhooks/mercadopago`

4. Render → `chama-delivery-teste` → Environment, variáveis:

   | KEY | VALUE de HOMOLOGAÇÃO |
   |---|---|
   | `MP_ACCESS_TOKEN` | Access Token de TESTE, somente no Render |
   | `MP_WEBHOOK_SECRET` | chave secreta Webhooks da mesma aplicação |
   | `MP_BASE_URL` | `https://chama-delivery-teste.onrender.com` (sem barra final) |
   | `MP_SANDBOX` | `true` |
   | `MP_PRODUCTION_ENABLED` | `false` |
   | `MP_COLLECTOR_ID` | ID da conta vendedora; recomendado também em sandbox |
   | `CHAMA_CHECKOUT_ENABLED` | `false` inicialmente; habilitar `true` SOMENTE durante teste supervisionado |

5. Confira se o deploy concluiu (`Live`). Na loja, verifique `GET /pagamentos/configuracao`; a opção Mercado Pago só fica ativa com credenciais válidas e checkout habilitado.
6. Com **contas de teste separadas de vendedor e comprador**, teste valores, pedido único, aprovação, pendência, rejeição, retorno, webhook assinado, duplicações, reembolso e reinício do Render. Na documentação do Mercado Pago, compras com credenciais de teste podem não produzir webhooks automáticos: use também a simulação na área Webhooks e o botão **Verificar pagamento** (consulta na API).
7. Volte `CHAMA_CHECKOUT_ENABLED=false` depois dos testes.

### Para iniciar pagamentos reais (SOMENTE após homologação e autorização da operação)

- Ative as credenciais de PRODUÇÃO na sua aplicação Mercado Pago e confirme aceite de sua categoria de negócio e requisitos do provedor.
- **Faça teste de pagamento e reembolso reais controlados**, contas corretas e auditoria do financeiro.
- Configure `MP_ACCESS_TOKEN` e `MP_WEBHOOK_SECRET` de PRODUÇÃO, `MP_SANDBOX=false`, `MP_PRODUCTION_ENABLED=true` e `MP_COLLECTOR_ID` com ID do vendedor correto. Sem o último par, a API fica desativada propositalmente.
- Atualize `MP_BASE_URL` somente se o domínio público mudar para `https://chamadelivery.com.br`. Atualize também as URLs Webhook de Produção.
- Habilite `CHAMA_CHECKOUT_ENABLED=true` apenas após todas as verificações concluídas.
- **Não use Render/Aiven gratuitos com MySQL que suspende por inatividade para operação real**. Use banco durável com backups e testes de restauração, hospedagem com disponibilidade, logs e alertas, HTTPS e domínio controlado.

## Rotas

- `POST /pedidos/checkout-mercadopago` — autenticado, JSON do checkout com `formaPagamento=MERCADO_PAGO`, `enderecoId`, `checkoutToken` UUID e `itens`.
- `GET /pedidos/{id}/mercadopago` — dono do pedido, recupera URL pendente.
- `POST /pedidos/{id}/mercadopago/consultar` — dono, confere status com o provedor.
- `POST /admin/pedidos/{id}/mercadopago/consultar` — só ADMIN.
- `POST /webhooks/mercadopago` — recebe evento assinado, consulta API, sem JWT.
- `POST /admin/pedidos/{id}/reembolso-mercadopago` — só ADMIN, após cancelar pedido pago.

## Observações de operação que ainda impedem declarar “pronto para inaugurar”

- **Não existe expiração automática da reserva de estoque** de pedidos que nunca concluem pagamento. Admin precisa cancelar esses pedidos manualmente; antes de produção deve haver política de expiração, conciliação e liberação de estoque sem risco de cobrança tardia.
- O Checkout Pro pode envolver **pagamento combinado/parcial**; esta versão confirma apenas pagamento individual com valor exato. Ordens com múltiplos pagamentos precisam de conciliação por merchant_order antes de entrega.
- Estornos, contestações (chargebacks), pagamentos tardios e devoluções operacionais exigem procedimentos e monitoramento adicionais.
- Necessário homologar comportamento de webhooks, reentrega, reembolsos, tentativas simultâneas, banco, estoque, contas, fiscalidade, maioridade e requisitos legais para bebidas alcoólicas.
- Checkout Pro via Preferences API permanece suportado, mas a documentação mais recente indica **Orders API como caminho recomendado para novas integrações**. Esta implementação usou a rota clássica para adequação ao checkout existente e deve ser avaliada para migração.
- `spring.jpa.hibernate.ddl-auto=update` é apenas para homologação; usar migrações versionadas para banco de produção.

Referências oficiais:
- https://www.mercadopago.com.br/developers/pt/docs/checkout-pro-preferences/overview
- https://www.mercadopago.com.br/developers/pt/docs/checkout-pro-preferences/payment-notifications
- https://www.mercadopago.com.br/developers/pt/docs/checkout-pro-preferences/integration-test/test-purchases
- https://www.mercadopago.com.br/developers/pt/reference/online-payments/checkout-pro-preferences/overview
