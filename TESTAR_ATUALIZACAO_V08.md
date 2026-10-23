# CHAMA DELIVERY — V08 (checkout e pagamentos, testes)

> **Versão de desenvolvimento, não homologada para cobranças comerciais.**
> Base: Chama Delivery V07.5. Não substitua o MySQL ou os arquivos de segredos.

## Como atualizar sem perder alterações

1. Pare `BackendApplication` no IntelliJ. Faça uma cópia da pasta `chama-delivery` e um backup separado do banco `chama_delivery` pelo programa MySQL que você já utiliza (não é preciso phpMyAdmin).
2. Extraia `Chama_Delivery_V08_Somente_Arquivos.zip`.
3. Copie o conteúdo da pasta `chama-delivery` extraída para dentro da pasta `chama-delivery` do GitHub; **não apague** seu `.git`, nem seu `backend/src/main/resources/application.properties` (ausente no pacote).
4. Inicie o MySQL e a classe `BackendApplication`. Ao iniciar, se `spring.jpa.hibernate.ddl-auto=update`, o Hibernate deverá criar colunas adicionais em `pedidos`. Confira o log; não tente criar tabelas manualmente sem consultar o esquema.
5. No navegador: `http://localhost:8081/`, e `Ctrl + Shift + R`.

## Teste 1 — Dinheiro e troco (sem dinheiro real)

- CLIENTE de desenvolvimento: `cliente.teste@chama.com` / `123456` (caso continue cadastrado).
- Adicione uma bebida. Abra carrinho e endereço; selecione a zona atendida já cadastrada.
- Escolha **Dinheiro na entrega** e informe um valor de troco maior que o pedido (por exemplo, R$ 20,00 para pedido de R$ 12,99).
- Confirme uma única vez. Verifique o pedido em **Meus pedidos**: pagamento `A receber na entrega` e o estoque descontado.
- Confira no ADMIN `http://localhost:8081/admin.html`: `admin@chama.com` / `123456`, se essa senha ainda existir no seu banco. Pedido deve mostrar dinheiro e valor de troco.
- Não marque como pago sem simular conscientemente o teste. Para um pedido de testes com motoboy, confirme o recebimento na tela dele para mudar o pagamento a PAGO junto da entrega.

## Teste 2 — Cartão na entrega (sem transação real)

- Faça novo pedido de teste selecionando **Cartão na entrega**. O campo de troco deve desaparecer.
- No painel do ADMIN, confirme que o método e o status aparecem.
- Em uma entrega atribuída, o motoboy confirma que recebeu na maquininha (simulação somente com banco de teste).

## Teste 3 — Reenvio e estoque concorrente

- A API recebe `checkoutToken` UUID por tentativa de checkout. Reenvios com o mesmo token e a mesma conta devem devolver o mesmo pedido sem repetir o desconto.
- **Não teste estoque concorrente diretamente no seu banco principal.** Os endpoints legados `/pedidos` (POST) e `/pedidos/checkout-teste` ficam desabilitados por padrão, pois contornariam o método de pagamento. Caso precise testar APIs antigas, habilite apenas no ambiente local `CHAMA_LEGACY_TEST_CHECKOUT_ENABLED=true`.
- O projeto contém `EstoqueConcorrenteIT`, incluindo um teste da última unidade e um de idempotência, ambos desabilitados por padrão. O teste `create-drop` só pode ser habilitado por `CHAMA_TEST_DB_URL=jdbc:mysql://.../chama_delivery_teste` em banco descartável criado separadamente.
- A interface mostra conflito caso o estoque seja consumido por outro cliente.

## Pix automático — SOMENTE Asaas Sandbox

- Por segurança, o Pix aparece desabilitado enquanto o backend não receber `ASAAS_SANDBOX_API_KEY` **de homologação** e `ASAAS_WEBHOOK_TOKEN` forte (mínimo 32 caracteres), fornecidos como variáveis de ambiente. **Nunca coloque chaves no GitHub, no Postman público ou nos arquivos estáticos**.
- O backend usa **exclusivamente** a URL fixa `https://api-sandbox.asaas.com/v3`. Esta versão não contém integração com a conta de produção.
- Com Sandbox configurado, pode criar cliente de homologação e cobrança QR Code para um pedido; o webhook em `/webhooks/asaas` valida header `asaas-access-token`, identificador da cobrança e valor antes de marcar `PAGO`.
- Configure webhooks **somente com uma URL HTTPS publicamente alcançável e controlada por você**, não localhost. É necessário homologar retries, reconciliação, cancelamento da cobrança e pagamentos após vencimento antes do uso real.
- A integração Pix mantém estoque reservado no pedido enquanto aguarda pagamento, **mas ainda não tem expiração/cancelamento automático seguro**. Cancelamentos podem exigir reembolso manual. Use exclusivamente Sandbox.
- A API nunca considera uma simples imagem/comprovante como prova de pagamento.

## O que ainda falta antes de usar comercialmente

**Obrigatório:** compilar e testar com seu MySQL, resolver eventual alteração da estrutura do banco, simular cancelamentos e pagamentos atrasados, implantar conciliação e expiração da reserva Pix, confirmar idade/documento presencial, revisar LGPD, cadastrar fotos reais e produtos, horários de funcionamento, configurar produção/HTTPS/domínio/backups, testar restrições e rate limiting, revisar regras de negócio e exigências legais da adega. O simples fato de iniciar o Spring Boot não comprova que está pronto para operar.

## Arquivos adicionados/alterados

- `Pedido.java`, `PedidoService.java`, DTOs de checkout, `PedidoController` e `AdminPedidoController`: método/status de pagamento, troco, idempotência e confirmação.
- `MotoboyService.java`, `ConfirmarEntregaDTO.java`, `motoboy.js`: pagamento recebido com verificação no encerramento.
- `PixController.java`, `PixPagamentoService.java`, `AsaasSandboxService.java`: integração opcional e exclusivamente de teste com Asaas.
- `SecurityConfig.java`: acesso público somente ao callback do provedor (com verificação do segredo), mantendo as demais rotas protegidas.
- `index.html`, `app.js`, CSS, `admin.js` e testes isolados: UX e relatórios.

### Aprendizado para a revisão final

Classes Java, DTO/record, enum de pagamento, transações JPA, trava pessimista, idempotência, HttpClient/RestClient, webhooks, autenticação JWT, tratamento de falhas e testes de concorrência.
