# CHAMA DELIVERY — Pix Mercado Pago (homologação LOCAL)

## O que foi implementado

- Nova opção **Pix pelo Mercado Pago (teste)**, separada do **Pix antigo Asaas** e do cartão existente.
- Endpoint `POST /pedidos/checkout-mercadopago-pix` para criar uma **order da Orders API** com `processing_mode=automatic`, `payment_method.id=pix`, `payment_method.type=bank_transfer`, idempotência e valor/frete conferidos no backend.
- Modal Pix: QR Code (se retornado), Pix Copia e Cola, link de instruções, consulta de status e recuperação de Pix pendente em **Meus pedidos**.
- Conciliação pelo mesmo **webhook Mercado Pago HMAC** corrigido no projeto. O backend consulta a order na API antes de marcar `PAGO`; o retorno de QR Code **jamais confirma pagamento**.
- Controles de administração/entrega adaptados para distinguir Pix Mercado Pago e impedir liberação sem pagamento.
- Testes novos: `MercadoPagoPixServiceTest` e `MercadoPagoPixWebhookTest`.
- **Padrão DESATIVADO**. A nova opção só é habilitada se `MP_PIX_ENABLED=true`, o checkout estiver ativo, a configuração MP for válida e o ambiente MP estiver em **teste** (`MP_SANDBOX=true`). O código não habilita Pix de produção.

## Como instalar (não sobrescreva seu projeto inteiro)

1. Faça backup do projeto local e interrompa somente o Spring Boot com `Ctrl+C`.
2. Extraia o ZIP do **patch** para a pasta **raiz do `chama-delivery`**, conservando as pastas `backend/src/...` e substituindo apenas os arquivos correspondentes. O ZIP contém arquivos COMPLETOS, não fragmentos de código.
3. **Não altere** `.chama-local-secrets.properties` durante a extração; o ZIP não contém arquivos privados nem `.git`.
4. Abra o IntelliJ na branch `feature/financeiro-mercado-pago`.
5. No terminal da pasta `backend`, execute:

   ```powershell
   .\mvnw.cmd "-Dtest=MercadoPagoPixServiceTest,MercadoPagoPixWebhookTest" test
   .\mvnw.cmd test
   ```

6. **Somente após `BUILD SUCCESS`** abra `backend/.chama-local-secrets.properties` no IntelliJ e adicione a linha:

   ```properties
   MP_PIX_ENABLED=true
   ```

   O arquivo é privado e deve continuar ignorado no Git. Confirme que `MP_SANDBOX=true`, `MP_PRODUCTION_ENABLED=false`, o checkout e `MP_BASE_URL` ainda estão com a configuração local já homologada. **Não compartilhe o conteúdo do arquivo**.
7. Reinicie o Spring Boot no diretório raiz:

   ```powershell
   powershell.exe -NoProfile -File .\scripts\iniciar-teste-local.ps1
   ```

   Mantenha o MySQL local e o túnel Cloudflare atual funcionando.
8. Abra `http://localhost:8081/pagamentos/configuracao`. O JSON deve conter `"mercadoPagoPixHabilitado":true`.
9. No navegador, use `Ctrl+F5` em `http://localhost:8081`, entre com **cliente de teste**, coloque um produto no carrinho, selecione endereço e escolha **Pix pelo Mercado Pago (teste)**.
10. A order poderá retornar QR Code/Copia e Cola/link de teste. **Não pague com banco, chave Pix, conta pessoal, cartão real nem dinheiro real**. O sandbox de Pix do Mercado Pago pode não permitir simular a liquidação como o cartão.
11. Confira no MySQL:

   ```sql
   SELECT id, forma_pagamento, status, status_pagamento, total, mp_preferencia_id
   FROM chama_delivery_teste.pedidos
   ORDER BY id DESC LIMIT 5;
   ```

   Esperado após gerar Pix: `forma_pagamento=MERCADO_PAGO_PIX`, `status=PENDENTE`, `status_pagamento=AGUARDANDO_MP` e `mp_preferencia_id` começando com `ORD...`. **PAGO somente se a API autenticada confirmar de verdade.**

## Limites e cuidados

- Pix pela Orders API usa QR Code/`ticket_url` e código Copia e Cola segundo a [documentação oficial](https://www.mercadopago.com.br/developers/pt/docs/checkout-api-orders/payment-integration/websites/pix).
- O [teste oficial de Pix](https://www.mercadopago.com.br/developers/pt/docs/checkout-api-orders/integration-test/pix) é baseado em criar/consultar orders na API; **não equivale** a pagar um Pix com banco real. O código não simula um pagamento aprovado.
- A aplicação **não foi conectada à sua conta Mercado Pago a partir daqui**. A criação remota de orders e o funcionamento ponta a ponta devem ser comprovados localmente com suas credenciais de teste.
- O webhook HMAC corrigido e as credenciais existentes foram **preservados**; não substitua o validador por versões antigas.
- Se a API retornar HTTP 400/422 na primeira order Pix de teste, **não use credenciais de produção e não tente pagar um QR real**. Precisamos examinar a resposta sanitizada da API/integração e as permissões da aplicação.
- Deixe `MP_PIX_ENABLED=false` ou remova a linha do arquivo privado para desligar o Pix novamente.
- Ao enviar para o GitHub, confira no GitHub Desktop que o arquivo `.chama-local-secrets.properties` continua ignorado e que o commit está apenas na branch de trabalho.

### Testes feitos ao preparar este ZIP

- Checagem estática de estrutura, flags, endpoints, HMAC e arquivos do frontend.
- `node --check` passou para `app.js`, `admin.js` e `motoboy.js`.
- **Não foi possível executar Maven neste ambiente**: a distribuição Maven exigida pelo wrapper não pôde ser baixada daqui. Execute os testes Maven no seu IntelliJ como acima para validar a compilação Java no projeto completo.
