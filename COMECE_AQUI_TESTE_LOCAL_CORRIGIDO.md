# CHAMA DELIVERY - VERSAO LOCAL CORRIGIDA (06/11/2026)

Este e o **projeto COMPLETO** (backend, frontend, Financeiro e Mercado Pago Orders),
com inicializacao local mais simples e protegida. Corrige o problema que fazia a
aplicacao tentar acessar `chama_delivery` em vez de `chama_delivery_teste` e
encerrar com `Could not resolve placeholder 'JWT_SECRET'`.

## FACIL: apenas uma vez

1. Extraia o ZIP em uma pasta **separada**. Faca backup da pasta atual antes de substituir.
2. Confira no MySQL Workbench que o banco LOCAL `chama_delivery_teste` existe
   (voce ja o criou; nao precisa ter tabelas).
3. Execute **`CONFIGURAR-TESTE-LOCAL.cmd`** com duplo clique.
4. Quando pedir, digite a **senha do MySQL local** (nao aparece na tela).
   Se o usuario nao for `root`, voce pode muda-lo na pergunta anterior.
5. Abra esta pasta no IntelliJ e rode `BackendApplication` como de costume.
   **Alternativa:** execute **`INICIAR-TESTE-LOCAL.cmd`**, sem usar a configuracao
   antiga do IntelliJ. Ele inicia o backend com o banco de teste de forma forcada.
6. Acesse `http://localhost:8081/` e teste o sistema local. Um banco novo nao
   contem usuarios ou produtos; crie os dados de teste pela interface.

## O que foi automatizado

- `spring.datasource.url`: por padrao `jdbc:mysql://localhost:3306/chama_delivery_teste`.
- `chama.checkout.enabled`: por padrao `false` (nenhum pagamento novo).
- `JWT_SECRET`: gerada automaticamente com bytes aleatorios criptograficos.
- `DB_PASSWORD`: solicitada **uma vez** e guardada SOMENTE no computador.
- Arquivo local `backend/.chama-local-secrets.properties` e **ignorado pelo Git**.
- `INICIAR-TESTE-LOCAL.cmd` forca `chama_delivery_teste`, inclusive se existir uma
  variavel `DB_URL` global apontando para outro banco.
- O perfil `render` e `backend/src/main/resources/application-render.properties`
  continuam separados, sem alteracao de credenciais da nuvem.

## Atencao a senha e a configuracao do IntelliJ

O arquivo privado gerado guarda sua senha local do MySQL no computador para
permitir o **Run** do IntelliJ. **Nunca compartilhe esse arquivo, nao envie
prints de seu conteudo e nao faça commit dele.** Se o projeto estiver em uma
pasta compartilhada, mantenha-o apenas na maquina pessoal.

A configuracao do IntelliJ **`Chama Delivery - Local`** pode conter variaveis
antigas que tem prioridade sobre `application.properties`. Pelo seu ultimo print,
ela continha apenas `MP_ACCESS_TOKEN`, o que nao afeta o banco de teste.
Se depois voce colocar `DB_URL` la, mantenha `chama_delivery_teste`.
Para **garantia de isolamento**, prefira `INICIAR-TESTE-LOCAL.cmd`.

## Mercado Pago

As classes de Checkout Pro / Orders, webhook e consulta estao no projeto, mas
as chamadas reais de pagamento estao **desativadas** no teste inicial.
O token de teste que voce guardou no IntelliJ **nao foi incluido** no ZIP.
Depois do teste local, precisaremos configurar uma URL HTTPS de homologacao,
o segredo do webhook e as credenciais no ambiente de teste; nao ative
pagamentos reais nem publique no Render antes de homologar o fluxo.

## Testes Maven

No terminal do IntelliJ, dentro de `backend`:

```powershell
.\mvnw.cmd clean test
```

**BUILD SUCCESS** valida compilacao/testes, mas nao garante que o ambiente de
pagamentos esteja homologado. Confirme no console do Spring Boot que aparece
`jdbc:mysql://localhost:3306/chama_delivery_teste` antes de fazer testes manuais.

## Arquivos incluidos

Projeto completo, documentacao original, frontend, backend, testes e scripts.
Sem `.git`, `.idea`, senhas, token Mercado Pago, segredos ou backup do MySQL.
