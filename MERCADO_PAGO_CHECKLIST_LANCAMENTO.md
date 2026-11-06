# CHAMA DELIVERY — Mercado Pago Checkout Pro / Orders

**Estado desta entrega:** implementação revisada, **não homologada com a conta real do usuário**. NÃO habilitar recebimento em produção até os testes de ponta a ponta.

## 1. O que o projeto faz

- Cria uma **order** via `POST /v1/orders`, com o valor total conferido no backend, referência externa e chave idempotente.
- Guarda o identificador e o link de checkout no pedido; não envia Access Token ao navegador.
- Recebe `POST /webhooks/mercadopago` em HTTPS, verifica `x-signature`, `x-request-id` e o `data.id` recebido por query. O webhook **não confirma pagamentos por si só**: faz `GET /v1/orders/{id}` autenticado.
- Compara order ID, referência, vendedor (quando configurado), moeda, total e total pago, além do status e da transação antes de atualizar `PAGO`.
- Antes de o ADM cancelar uma order ainda não paga, cancela a cobrança no Mercado Pago e exige confirmação. Se já estiver paga, segue o fluxo de cancelamento + reembolso. Reembolsa total somente quando o ADM já cancelou o pedido. Não contabiliza reembolso parcial como venda integral quitada.
- Trata order expirada/cancelada/falha **confirmada por GET**, cancelando o pedido e repondo o estoque uma vez. Trata contestações sem manter `PAGO`.
- Opcionalmente reconcilia orders pendentes a cada cinco minutos, para recuperar webhooks perdidos. Consulte os limites descritos abaixo.

## 2. Configurar ambiente de TESTE sem tocar no Render produtivo

Use um backend de **staging com HTTPS público** (por exemplo, serviço Render SEPARADO), conectado a banco **isolado** e com `SPRING_PROFILES_ACTIVE=render`. Um endereço `http://localhost` não recebe webhooks de Mercado Pago. NÃO conecte o staging ao Aiven produtivo.

Variáveis obrigatórias no staging (somente no painel do host, nunca no Git):

| Variável | O que definir |
|---|---|
| `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` | Banco staging isolado |
| `JWT_SECRET` | Chave forte exclusiva do staging |
| `CHAMA_CHECKOUT_ENABLED` | `true`, **somente quando iniciar os testes** |
| `MP_ACCESS_TOKEN` | Access Token da aba **Teste** da sua aplicação Mercado Pago |
| `MP_WEBHOOK_SECRET` | Assinatura secreta da aba **Teste** em Configuração de Webhooks |
| `MP_BASE_URL` | URL HTTPS pública do staging, sem barra final, ex.: `https://exemplo.onrender.com` |
| `MP_SANDBOX` | `true` |
| `MP_PRODUCTION_ENABLED` | `false` |
| `MP_COLLECTOR_ID` | ID do vendedor de teste, quando fornecido; recomendável conferir |
| `MP_RECONCILIACAO_HABILITADA` | `true`, depois de configurar o webhook |
| `HIBERNATE_DDL_AUTO` | `update` **somente no banco staging vazio**; em seguida `validate` |

Em Mercado Pago Developers → **Sua aplicação Chama Delivery** → **Configuração de Webhooks** → **Teste**, defina a URL **`https://SEU-STAGING/webhooks/mercadopago`**, selecione **Order (Mercado Pago)**, salve, copie a assinatura secreta para `MP_WEBHOOK_SECRET` e reinicie o backend de staging. *Não copie o segredo para o chat.*

Abra `https://SEU-STAGING/pagamentos/configuracao` e confirme os três booleanos: `checkoutHabilitado=true`, `mercadoPagoHabilitado=true`, `mercadoPagoTeste=true`. Se a integração estiver `false`, confira token, secret e URL HTTPS (o backend recusa `localhost` e barra no final).

## 3. Testes obrigatórios antes de abrir ao público

1. Cadastre no staging um cliente, um ADMIN, uma zona de entrega e produto com estoque e custo. Faça um pedido pequeno de **teste** e selecione Mercado Pago.
2. Confira que o checkout abre **no domínio do Mercado Pago** e que o pedido fica inicialmente `AGUARDANDO_MP`.
3. Use os **cartões e dados de teste oficiais do Checkout Pro via Orders** em janela anônima. Teste aprovado, recusado e pendente, sem transferências reais.
4. Confira o webhook em Developers → Início → Webhooks: entrega com código HTTP 200. No Chama, use "Verificar pagamento" ou o botão de consulta no ADM. Só a API autenticada pode marcar o pedido `PAGO`.
5. Confirme que pedido pago aparece no ADM, entra no Financeiro e pode seguir o fluxo de entrega. Pedido recusado/cancelado/expirado **não** deve ser tratado como pago e, após conciliação, deve liberar o estoque.
6. Faça um reembolso **de teste** de um pedido pago e cancelado pelo ADM. Confirme `CANCELADO`/reembolso no Mercado Pago. Teste webhook repetido e indisponibilidade do provedor; o sistema não pode marcar pagamento incorretamente.
7. Rode `cd backend` e `./mvnw.cmd clean test` no Windows. Revise também cenários de login, idade, frete, estoque e Financeiro antes do deploy.

**Observação:** Pix no Checkout Pro depende das opções disponíveis para a conta e o país. Não assumir que todos os meios estarão ativos sem conferência no checkout.

## 4. Migração e produção

**Não faça merge na `main` até terminar os testes.** Faça backup do banco Aiven de produção e compare o schema antes de qualquer atualização. O arquivo `migrations/001_financeiro_mysql8_REVISAR.sql` é um *exemplo aditivo* do Financeiro, para revisão; NÃO aplique cegamente. O perfil `render` usa `HIBERNATE_DDL_AUTO=validate` por padrão; isso evita que um deploy altere tabelas silenciosamente. Migre o banco de produção de forma controlada antes de habilitar o checkout.

No Mercado Pago Developers, habilite **Credenciais → Produção** e **Webhooks → Produção**. Configure os segredos e a URL HTTPS de produção no Render, separadamente dos de teste. Confira:

| Variável | Produção |
|---|---|
| `MP_ACCESS_TOKEN` | Token **de produção** |
| `MP_WEBHOOK_SECRET` | Assinatura do webhook **de produção** |
| `MP_BASE_URL` | HTTPS do CHAMA DELIVERY online, sem barra no final |
| `MP_COLLECTOR_ID` | ID do vendedor **de produção** |
| `MP_SANDBOX` | `false` |
| `MP_PRODUCTION_ENABLED` | `true` |
| `CHAMA_CHECKOUT_ENABLED` | Manter `false` até todos os testes e migração concluídos, depois `true` |
| `MP_RECONCILIACAO_HABILITADA` | `true` após webhook configurado |
| `HIBERNATE_DDL_AUTO` | `validate` |

Depois de publicar a branch testada e ativar o ambiente real, faça um **pagamento de baixo valor controlado**, acompanhe no painel do Mercado Pago, confira a confirmação no ADMIN e execute o procedimento de reembolso se necessário.

## 5. Limites e notas operacionais

- A conciliação automática é **opcional** (`MP_RECONCILIACAO_HABILITADA`) e consulta até 50 orders pendentes por rodada. Não é substituto para monitorar webhooks nem resolve automaticamente pedidos do fluxo antigo Preferences.
- `MP_BASE_URL` serve para os redirecionamentos e exige um HTTPS público, sem barra final. A validação de webhooks exige a assinatura secreta correta por ambiente.
- Os testes automatizados cobrem validação e estado de pedidos; **não substituem** um pagamento de homologação na conta do usuário.
- Para vendas de bebidas alcoólicas, mantenha verificações de idade e entrega e confira regras legais locais e condições do provedor.
- Se qualquer token foi exposto publicamente, gere outro no painel do Mercado Pago, sem jamais colocá-lo no GitHub.

Fontes oficiais: https://www.mercadopago.com.br/developers/pt/docs/checkout-pro-orders/create-order e https://www.mercadopago.com.br/developers/pt/docs/checkout-pro-orders/notifications e https://www.mercadopago.com.br/developers/pt/docs/checkout-pro-orders/go-to-production
