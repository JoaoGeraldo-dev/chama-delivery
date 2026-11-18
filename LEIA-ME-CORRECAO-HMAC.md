# CHAMA DELIVERY — Correção de HMAC em Orders (maiúsculas)

## Evidência encontrada

O terminal de 08/11/2026, 11:05, mostrou:

`MP webhook HMAC: request_id_presente=true, id_contem_maiusculas=true, ts_digitos=10, hipotese=id_sem_minusculas`

No validador anterior, `id_sem_minusculas` só aparecia se o HMAC recebido fosse IGUAL ao HMAC calculado com o `data.id` ORIGINAL, contendo maiúsculas, e a chave configurada. Isso explica o `401`: o validador principal convertia `data.id` para minúsculas antes de calcular a assinatura, descartando o HMAC válido.

## Correção implementada

- Valida o HMAC-SHA256 usando primeiramente o `data.id` exato da query, sem transformar o identificador.
- Para compatibilidade, também compara a versão minúscula **somente se o HMAC correspondente for válido**.
- Mantém a verificação do timestamp, `x-signature`, `x-request-id` e comparação em tempo constante.
- Continua retornando `401` quando nenhuma assinatura confere. Não há bypass.
- Inclui seis testes de regressão em `MercadoPagoWebhookCaseOriginalTest.java`.
- O diagnóstico `MP_WEBHOOK_DIAGNOSTICO=true` registra `MP webhook HMAC autenticado: id_original_assinado` quando a assinatura literal (maiúscula) for validada, sem mostrar segredos ou hashes.

## Instalação

1. Faça backup dos arquivos locais e pare apenas o Spring Boot (`Ctrl+C`).
2. Extraia **este ZIP na pasta raiz `chama-delivery`**, respeitando a estrutura `backend/src/...`, e substitua apenas os arquivos indicados.
3. No terminal PowerShell do IntelliJ, execute:

   ```powershell
   cd "C:\Users\João Geraldo\Documents\GitHub\chama-delivery\backend"
   .\mvnw.cmd "-Dtest=MercadoPagoWebhookValidatorTest,MercadoPagoWebhookVetoresIndependentesTest,MercadoPagoWebhookCaseOriginalTest" test
   ```

4. Com `BUILD SUCCESS`, reinicie o Spring Boot com o script `iniciar-teste-local.ps1` da pasta raiz.
5. Confira que o Cloudflare Tunnel atual está ativo e acessível, sem trocar assinaturas secretas.
6. Execute **uma única** simulação do evento `Order (Mercado Pago)`. Veja se deixa de existir `hmac_divergente`.
7. Mesmo com HTTP 200, confira a conciliação do pagamento no MySQL e os estados no ADM; o simulador sozinho não homologa toda a automação.

## Observações

- Esse patch não altera banco, checkout, configurações privadas, Render/Aiven, chave secreta ou Cloudflare.
- É um patch apenas com o validador, seis testes adicionais e este README.
- Testes completos Maven deverão ser executados no seu Windows: o ambiente em que o ZIP foi montado não tem Maven/cache de dependências do Spring instalado.
- A correção é sustentada pelo diagnóstico criptográfico específico da sua notificação, mas ainda necessita confirmação com uma nova entrega real do simulador.
