# CHAMA DELIVERY — Pacote completo (Financeiro + Checkout Pro / Orders)

**Data:** 06/11/2026. **Status:** código preparado para homologação; integração externa real e testes Java ainda pendentes.

## O que este ZIP inclui

- Projeto Java 21 + Spring Boot inteiro: `backend/pom.xml`, `mvnw.cmd`, código-fonte, frontend estático, testes e arquivos de configuração de exemplo.
- Aba **Financeiro** do ADM (compras de estoque, custos, gráficos e cálculo de lucro bruto), integrada na cópia deste pacote.
- Novo fluxo Checkout Pro: `POST /v1/orders`, leitura do `checkout_url`, conciliação `GET /v1/orders/{id}`, reembolso `POST /v1/orders/{id}/refund`.
- Webhook assinado no evento **Order (Mercado Pago)**. Ações de pagamento não confiam em `mp_return=success` nem no corpo do webhook sem consultar a API do Mercado Pago.
- Compatibilidade com consultas e reembolsos de pedidos **antigos** criados pela API de Preferences.
- Testes unitários adicionais de valor, ID, vendedor, moeda e status de orders.

## ANTES DE INSTALAR

1. Faça **backup do projeto atual**, inclusive das suas alterações locais (IntelliJ) e **backup do banco MySQL/Aiven**. Não abra este ZIP diretamente sobre a pasta original.
2. Extraia o ZIP em uma pasta **separada** e abra a pasta `chama-delivery` no IntelliJ. Se solicitado, importe `backend/pom.xml` como projeto Maven.
3. Este ZIP não inclui `.git`, `.idea`, dados do Postman nem tokens, senhas e credenciais. A configuração **Run > Edit Configurations** do IntelliJ não acompanha o ZIP.
4. O `application.properties` foi sanitizado. Reaproveite suas **variáveis de ambiente** locais; não copie para o GitHub senhas antigas.
5. Não publique no Render antes de concluir os testes em ambiente separado.

## Variáveis necessárias no IntelliJ — Run > Edit Configurations > Chama Delivery - Local

Configure cada valor no **Environment variables** (não grave os segredos no código):

| Variável | O que informar |
|---|---|
| `DB_URL` | Sua URL JDBC do MySQL/Aiven (ou deixe vazio se estiver usando MySQL local na porta padrão) |
| `DB_USER` | Usuário do banco de desenvolvimento |
| `DB_PASSWORD` | Senha do banco de desenvolvimento |
| `JWT_SECRET` | Segredo JWT do seu ambiente local anterior, mantido PRIVADO (idealmente girado antes da produção) |
| `MP_ACCESS_TOKEN` | Access Token de **TESTE** (não a Public Key), sem espaços |
| `MP_BASE_URL` | URL **HTTPS pública**, sem `/` no fim, que aponta ao backend de homologação; usada nas URLs de retorno |
| `MP_WEBHOOK_SECRET` | Assinatura secreta dos Webhooks do ambiente **Teste** no Mercado Pago Developers |
| `MP_SANDBOX` | `true` durante todos os testes |
| `CHAMA_CHECKOUT_ENABLED` | `true` apenas durante os testes em ambiente isolado |
| `MP_COLLECTOR_ID` | Opcional em teste: User ID da conta **vendedora** de teste; em produção, obrigatório |
| `MP_PRODUCTION_ENABLED` | `false` até homologação efetivamente concluída |

> `MP_BASE_URL` deve ser HTTPS. `http://localhost:8081` não serve para Webhooks ou URLs externas do Mercado Pago. Use um serviço *staging* separado no Render ou um túnel HTTPS que aponte ao backend local. A URL precisa receber `POST /webhooks/mercadopago` no **mesmo backend** que salva os pedidos, acessando o mesmo banco de testes. Não aponte Webhooks de teste ao Render de produção.

**Importante:** como você só configurou `MP_ACCESS_TOKEN` no IntelliJ até agora, o Checkout Pro continuará indisponível até definir `MP_BASE_URL`; para confirmação automática, também configure `MP_WEBHOOK_SECRET` e o webhook.

## Configurar Webhook no Mercado Pago

Mercado Pago Developers > Integrações > Chama Delivery > **Teste** > **Configuração de webhooks**:

1. URL: `https://SEU-BACKEND-DE-TESTE/webhooks/mercadopago`.
2. Escolha o evento **Order (Mercado Pago)** e salve.
3. Guarde a **assinatura secreta** no `MP_WEBHOOK_SECRET` (apenas no ambiente de desenvolvimento/staging).
4. O aplicativo espera `type=order`, `data.id` com ID alfanumérico e headers `x-signature` e `x-request-id`.
5. Para pedidos antigos, o sistema ainda aceita o evento `payment`, assinado, caso precise de conciliação legada.

## Testar sem cobrança real

No terminal do IntelliJ, dentro de `backend`:

```powershell
.\mvnw.cmd clean test
```

Depois, com um **banco de testes** e as variáveis prontas, rode `BackendApplication`, faça um pedido pequeno pela opção Mercado Pago usando uma conta **compradora de teste**, conclua o checkout de teste e valide:

1. Página de pagamento tem domínio oficial `mercadopago.com.br`.
2. Pedido começa em `AGUARDANDO_MP` e **não** avança para entrega antes de confirmado.
3. Após webhook válido e `GET /v1/orders/{id}`, muda para `PAGO` apenas se houver `processed` + `accredited`, valor exato e vendedor/moeda corretos.
4. O ADMIN também pode consultar o status na tela de pedidos quando o webhook não chegar.
5. Cancelamento de pedido pago gera `REEMBOLSO_PENDENTE`. Reembolso total pelo ADMIN só muda para `CANCELADO` após confirmação do Mercado Pago.
6. A aba Financeiro continua usando dados do pedido e estoque; taxas do Mercado Pago não entram no lucro bruto automaticamente.

**Atenção**: o método de reembolso pode executar uma operação no Mercado Pago. Mantenha exclusivamente as credenciais de teste durante os primeiros ensaios.

## Arquitetura / compatibilidade

- Para preservar o esquema MySQL anterior, o ID da nova order é gravado provisoriamente na coluna existente `mp_preferencia_id`. Novas orders começam por `ORD`; identificadores antigos continuam tratados pelo caminho Preferences.
- O antigo endpoint de Pix/Asaas não foi modificado.
- As variáveis de Render continuam declaradas em `backend/src/main/resources/application-render.properties` e `CHAMA_CHECKOUT_ENABLED` fica desligado por padrão.
- Faça backup do banco antes de executar esta versão: com `ddl-auto=update`, os campos de Financeiro podem atualizar o esquema em bancos de homologação.
- Os arquivos originais `.git` e `.idea` foram excluídos intencionalmente. Faça commit só **após** revisar e testar as alterações no seu repositório original.

## O que ainda depende de ação manual

- Inserir seus próprios tokens/segredos em variáveis de ambiente.
- Informar URL HTTPS pública e criar o Webhook no painel Mercado Pago.
- Executar os testes no IntelliJ e simular o pagamento completo com conta compradora de teste.
- Homologar em um ambiente de staging antes de publicar no Render de produção.
- **Não houve chamadas reais à API Mercado Pago, nem criação de pedidos, alteração do banco ou deploy ao vivo por este pacote.**

## Fontes oficiais consultadas

- Criar Order: https://www.mercadopago.com.br/developers/pt/docs/checkout-pro-orders/create-order
- URLs de retorno: https://www.mercadopago.com.br/developers/pt/docs/checkout-pro-orders/web-integration/configure-back-urls
- Webhooks: https://www.mercadopago.com.br/developers/pt/docs/checkout-pro-orders/notifications
- Reembolso de Order: https://www.mercadopago.com.br/developers/pt/reference/online-payments/checkout-pro/refund-order/post
