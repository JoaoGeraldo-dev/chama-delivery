# Chama Delivery V09.6.4 — correção dos testes Maven

## Diagnóstico baseado no log real de 04/11/2026

- **86 arquivos de produção e 16 de teste compilados** com Java 21.
- **50 testes executados: 48 aprovados, 2 erros**.
- `BackendApplicationTests.contextLoads`: `java.net.ConnectException: Connection refused` ao conectar ao MySQL local. `Unable to determine Dialect` é erro secundário.
- `MercadoPagoPaymentVerificationTest.naoAprovaReferenciaDiferente`: o serviço corretamente responde HTTP 503 quando o webhook cita o pedido 8 ausente (permitindo nova tentativa); o teste anterior não esperava a exceção.

## Correções

1. `BackendApplicationTests` agora roda **somente** quando `CHAMA_TEST_DB_URL` é explicitamente definido para um banco MySQL descartável **chama_delivery_teste**. Sem essa configuração, é ignorado (skip). Quando executado, usa a URL fornecida e `create-drop`, isto é, **destrói as tabelas do banco de teste**. NÃO aponte para o banco normal ou Aiven.
2. O teste do Mercado Pago agora exige o HTTP 503, mantém o pedido 7 como AGUARDANDO_MP e verifica a tentativa de procurar pedido 8. A lógica de segurança de produção não foi alterada.

## Instalação segura

- Se a V09.6.3 já está na sua pasta: extraia o ZIP de **atualização** e copie a pasta `chama-delivery` sobre a existente. Substitua os dois arquivos `.java` e acrescente este guia.
- Não remova `.git` ou `backend/src/main/resources/application.properties`.
- No GitHub Desktop, **não faça commit em main** até os testes passarem. Prefira uma branch de validação.
- No IntelliJ abra o terminal na pasta raiz e execute:

```powershell
cd backend
.\mvnw.cmd -B -ntp clean test
```

**Esperado com banco de teste NÃO configurado:** 49 aprovados e 1 ignorado, `BUILD SUCCESS`, se nenhum outro teste falhar. Este é um resultado esperado, **não comprovado neste ambiente**.

**Para executar testes de integração completos:** use APENAS um MySQL descartável chamado `chama_delivery_teste` e configure `CHAMA_TEST_DB_URL`, `CHAMA_TEST_DB_USER`, `CHAMA_TEST_DB_PASSWORD`. O workflow do GitHub Actions já disponibiliza esse banco temporário; ele irá executar `contextLoads` e `EstoqueConcorrenteIT`.

## Limitações

- Os dois testes foram revisados a partir do log e da origem Java, mas **Maven não foi executado nesta sessão** porque o download do Maven Wrapper está bloqueado pelo ambiente.
- `BUILD SUCCESS` local sem banco de teste valida apenas a suíte unitária; não comprova o banco, o Mercado Pago real, nem o lançamento.
- Render pode ter iniciado deploy automático ao receber o Push na `main`; confira o painel sem repetir o deploy manual até avaliar o status.
