# CHAMA DELIVERY — Diagnóstico do webhook Mercado Pago (ambiente LOCAL)

## O que foi investigado

Problema reportado: Simulador Mercado Pago → URL Cloudflare → Spring Boot recebe o POST, mas devolve `401 UNAUTHORIZED`; log atual: `hmac_divergente`.

**Fatos já observados:**
- O endpoint recebe a requisição HTTPS: não é o erro anterior `502` do Cloudflare.
- O Java consegue extrair `ts` e `v1`; a divergência acontece no HMAC.
- O usuário comparou a chave do arquivo local com a chave *revelada* no painel: iguais. Isso ainda não comprova que o processo Java carregou a mesma configuração.
- A estrutura do manifest no validador corresponde à documentação oficial atual: `id:<data.id em minúsculas>;request-id:<x-request-id>;ts:<ts>;` (pares ausentes omitidos).
- O simulador externo não está disponível para ser disparado de dentro deste pacote; **não há confirmação de resolução do webhook real**.

## Arquivos alterados ou acrescentados

1. `backend/src/main/java/com/chamadelivery/backend/service/MercadoPagoWebhookValidator.java` — HMAC preservado, diagnóstico de variantes *somente de leitura*. Um HMAC divergente continua a retornar `401`, mesmo que alguma variante alternativa tenha coincidido.
2. `backend/src/main/java/com/chamadelivery/backend/service/MercadoPagoWebhookDiagnostico.java` — nova classe Spring que registra **somente os 12 primeiros hexadecimais do SHA-256 da chave efetiva em memória**, o tamanho e a origem da variável. Nenhum token/segredo é exposto.
3. `backend/src/test/java/com/chamadelivery/backend/service/MercadoPagoWebhookVetoresIndependentesTest.java` — vetor HMAC esperado calculado por Python independentemente, e teste de que variante não é aceita.
4. `scripts/iniciar-teste-local.ps1` — habilita somente no teste local `MP_WEBHOOK_DIAGNOSTICO=true`.
5. `scripts/COMPARAR-CHAVE-WEBHOOK.ps1` — calcula a mesma impressão digital no arquivo privado do computador, **sem imprimir a chave**.

## Instalação SEM apagar seus segredos

**Faça um backup do projeto primeiro.** Descompacte o ZIP do patch sobre a pasta raiz `chama-delivery` (a pasta que contém `backend` e `scripts`) e permita a substituição dos arquivos indicados. Se usar o ZIP completo, também há a pasta `chama-delivery` na raiz dele; copie a pasta para o diretório GitHub sem substituir sua pasta privada.

NÃO substitua nem envie: `backend/.chama-local-secrets.properties`, `.git`, banco MySQL, imagens privadas ou arquivos de configuração pessoal. Esses itens **não estão incluídos em nenhum ZIP de entrega**.

Não execute em produção; trabalhe somente na branch `feature/financeiro-mercado-pago`, com banco `chama_delivery_teste`, no IntelliJ.

## Quando voltar ao computador

### 1) Compilar e testar em `backend`

```powershell
cd "C:\Users\João Geraldo\Documents\GitHub\chama-delivery\backend"
.\mvnw.cmd "-Dtest=MercadoPagoWebhookValidatorTest,MercadoPagoWebhookVetoresIndependentesTest" test
```

Esperado: `BUILD SUCCESS` e `Failures: 0, Errors: 0`.

### 2) Comparar chave carregada no processo Java

Abra outro terminal na **raiz** do projeto e execute:

```powershell
cd "C:\Users\João Geraldo\Documents\GitHub\chama-delivery"
.\scripts\COMPARAR-CHAVE-WEBHOOK.ps1
```

Aparecerá algo como `ARQUIVO PRIVADO: chave_sha256_12=012345abcdef` (**exemplo fictício**).

Inicie o Spring Boot com nosso script local:

```powershell
powershell.exe -NoProfile -File .\scripts\iniciar-teste-local.ps1
```

No terminal do Spring Boot, encontre a linha: `MP webhook config: chave_efetiva_sha256_12=...`.

**As duas impressões digitais de 12 caracteres precisam ser iguais.**

- Se forem **diferentes**, a configuração carregada está vindo de outra fonte ou um valor sofreu alteração. Não simule. Confira `MP_WEBHOOK_SECRET` na variável de ambiente do **processo que iniciou o Spring**, arquivos de importação e valor de `chama.mp.webhook-secret`. Não publique o segredo.
- Se forem **iguais**, a chave foi carregada corretamente. Então precisamos verificar a assinatura feita pelo Mercado Pago em uma nova notificação.

### 3) Somente depois, simular *uma vez*

Com Spring Boot e Cloudflare ativos e a URL do Quick Tunnel atualizada no painel de **Teste**, simule `Order (Mercado Pago)` usando o ID de teste do pedido #2 e confira as linhas novas do Java.

Se aparecer `MP webhook HMAC: ... hipotese=...`:

- `id_sem_minusculas`: o provedor pode ter assinado ID com caixa original; não altere o algoritmo sem confirmar com suporte/documentação.
- `request_id_omitido`: assinou sem o header recebido; pode haver diferença no transporte da assinatura.
- `id_omitido`: assinou sem campo `id`.
- `request_id_com_espacos`: header pode ter sido alterado ao passar pelo proxy.
- `nenhuma_variante_conhecida`: normalmente aponta para chave efetiva diferente da chave usada pelo provedor ou dados de assinatura que não correspondem às convenções conhecidas. Nesse caso, pedir ao suporte do Mercado Pago a verificação de `x-request-id`, da assinatura usada na simulação e do evento da aplicação de **Teste**.

Nenhum dos casos deve ser resolvido **desativando a validação**.

### 4) Só depois da autenticação funcionar

O recebimento `HTTP 200` não comprova pagamento. Fazer um *novo pedido de teste* e validar que o status **financeiro** vai a `PAGO` automaticamente, enquanto o status **operacional** continua `PENDENTE` até a aprovação do ADM. A `order` #2 foi previamente conciliada manualmente e não permite observar essa mudança novamente.

## Limites de validação neste ambiente

Foi executada compilação `javac` com Java 21 e quatro testes isolados com stubs mínimos: HMAC contra vetor Python, assinatura válida, rejeição de chave errada e execução do componente de diagnóstico. **Não** foi possível executar o `mvnw` do projeto inteiro com Spring Boot, não houve conexão com MySQL de seu Windows e não foi realizada simulação Mercado Pago externa. Essa parte precisa ser conferida localmente.

## Segurança

- ZIP recebido continha `.git` e arquivo de segredos. Os ZIPs devolvidos **não contêm** `.git`, arquivos de segredos, `target`, binários do build ou quaisquer senhas coladas.
- Não compartilhar o arquivo privado, cabeçalho `x-signature` completo, `x-request-id`, Access Token ou JWT.
- Se esse ZIP anterior saiu do seu ambiente privado, considere **rotacionar as credenciais expostas**, depois de guardar a versão correta no computador.
- Código e configurações de produção NÃO foram alterados. Testes continuam no banco local `chama_delivery_teste`.
