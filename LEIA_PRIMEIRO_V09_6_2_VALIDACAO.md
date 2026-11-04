# Chama Delivery V09.6.2 — Correção verificada dos testes de entrega

## Diagnóstico confirmado

A classe `ConfirmarEntregaDTO` define dois parâmetros booleanos:
- `documentoEIdadeConferidos`
- `pagamentoRecebido`

No pacote V09.6.1, as quatro chamadas em `MotoboyServiceTest.java` ainda passavam somente um booleano. O Java 21 emite o erro **constructor ConfirmarEntregaDTO cannot be applied to given types**. Trata-se de código de teste desatualizado, não de configuração do IntelliJ ou do MySQL.

## Alterações da V09.6.2

- Atualizados os quatro construtores antigos de `ConfirmarEntregaDTO` para dois argumentos.
- Adicionados cinco testes unitários de regressão (total de nove no arquivo), verificando:
  1. Recebimento de dinheiro na entrega.
  2. Recebimento de cartão na entrega.
  3. Bloqueio da entrega com Mercado Pago ainda pendente.
  4. Entrega com Mercado Pago pago, sem cobrar uma segunda vez.
  5. Conferência de documento em pedido alcoólico, mesmo já pago online.
- Preservado todo o restante do projeto V09.6.1, incluindo `UsuarioRepository.findByIdForUpdate(Long)`.

## Validações feitas neste ambiente

- **Java 21 / javac:** compilaram o `MotoboyService` original, o record `ConfirmarEntregaDTO` original e o `MotoboyServiceTest` corrigido, vinculados a *stubs* mínimos de JUnit, Mockito e Spring/JPA para checar as assinaturas.
- **Regras de entrega:** 9 cenários e 16 verificações foram executados no `MotoboyService` original sob um harness de Java 21 com repositório falso; todos passaram.
- **DTOs record:** 21 chamadas a construtores record examinadas, sem incompatibilidade de quantidade de parâmetros.
- **Frontend:** 7 scripts JavaScript passaram em `node --check`.
- **ZIPs:** integridade e estrutura conferidas.

### O que NÃO foi possível validar daqui

Não houve execução do `mvn test` do projeto inteiro, nem subida da aplicação com MySQL, nem homologação de pagamentos Mercado Pago. Este ambiente não tem Maven/dependências Spring Boot 4 disponíveis e não consegue resolver o repositório Maven Central. A compilação isolada acima é útil, mas **não equivale a uma compilação Maven completa ou à aprovação do sistema para produção**.

## Como instalar e testar no Windows

1. Faça backup do projeto atual. Não altere o banco online nem o Render.
2. Pare o Spring Boot no IntelliJ.
3. Se você já instalou a V09.6.1, extraia `Chama_Delivery_V09_6_2_Correcao_Testes.zip` e copie a pasta `chama-delivery` por cima da sua pasta do projeto, confirmando a substituição do teste `backend/src/test/java/com/chamadelivery/backend/MotoboyServiceTest.java`.
4. Caso seu código ainda seja anterior, use `Chama_Delivery_V09_6_2_Projeto_Completo.zip` e preserve `.git` e seu `backend/src/main/resources/application.properties` local.
5. Abra o projeto no IntelliJ e rode **Maven > Reload All Maven Projects**.
6. No terminal do IntelliJ, dentro da pasta `backend`, execute:

   ```powershell
   .\mvnw.cmd -DskipTests package
   .\mvnw.cmd test
   ```

   O primeiro comando **compila os testes sem executá-los** (e encontra erros de construtor). O segundo executa a suíte, inclusive o teste de contexto que pode depender do seu MySQL local. Inicie o WampServer/MySQL antes do segundo comando.
7. Se os dois comandos passarem, execute `BackendApplication` e abra `http://localhost:8081`.
8. Teste login, catálogo, pedidos e motoboy. Depois configuraremos o Mercado Pago com credenciais de **teste**, sem habilitar cobranças reais.
9. Faça Commit/Push **somente após** os testes locais e conferência das configurações.

**Nota:** caso um erro diferente apareça, envie as primeiras linhas vermelhas do console `Build`/`Run`; não faça deploy no Render até a validação.
