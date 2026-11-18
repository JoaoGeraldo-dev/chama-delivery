# Chama Delivery

**Aplicação full-stack de delivery de bebidas** desenvolvida para estudo e portfólio, com fluxo de compra, gestão administrativa e acompanhamento de entregas.

> **Status:** MVP funcional em desenvolvimento/homologação. Esta versão demonstra arquitetura, regras de negócio e testes automatizados, mas **não deve receber pedidos/pagamentos reais** antes da homologação operacional e financeira.

## O que o projeto oferece

| Área | Funcionalidades implementadas no código |
| --- | --- |
| Cliente | Catálogo e busca, carrinho, login/cadastro, endereços, frete por zona, checkout, histórico de pedidos e notificações |
| Administração | Produtos e categorias, estoque, pedidos, entregadores, zonas de entrega, contas administrativas e painel financeiro |
| Entregador | Visualização das entregas atribuídas e confirmação de entrega |
| Segurança | Autenticação com JWT, permissões por papel (CLIENTE, ADMIN, ENTREGADOR) e validações no servidor |
| Pagamentos | Dinheiro e cartão na entrega; integração Mercado Pago Orders/Checkout Pro e Pix de homologação com confirmação por API e webhook assinado |

**Importante:** a presença da integração de pagamento no código não significa aprovação para uso comercial. Recursos do Mercado Pago dependem de flags e credenciais de teste; o Pix pela API Orders está explicitamente restrito à homologação nesta versão.

## Tecnologias

- **Java 21**, **Spring Boot 4.1.1**, Spring Security, Spring Data JPA, Maven
- **MySQL 8** (local e opção de hospedagem no Aiven)
- **HTML5, CSS3 e JavaScript** sem framework no frontend
- **JWT**, BCrypt, APIs REST, transações, validações e controle de estoque
- Integração com **Mercado Pago** e configuração de deploy com **Docker/Render**
- **GitHub Actions** com banco MySQL descartável para testes de integração

## Arquitetura

```mermaid
flowchart LR
  UI[Cliente / ADMIN / Entregador<br/>HTML, CSS, JS] --> API[Java / Spring Boot<br/>REST API]
  API --> AUTH[Spring Security / JWT]
  API --> DB[(MySQL)]
  API --> MP[Mercado Pago<br/>somente homologação]
  MP --> WEBHOOK[Webhook autenticado]
  WEBHOOK --> API
```

## Como executar localmente

**Pré-requisitos:** JDK 21, MySQL 8, acesso às dependências Maven e terminal.

1. Crie uma base MySQL **local e descartável**, separada de qualquer base de produção.
2. Copie `backend/src/main/resources/application.properties.example` para `backend/src/main/resources/application.properties`.
3. Configure **localmente**, sem commitar credenciais, as variáveis `DB_URL`, `DB_USER`, `DB_PASSWORD` e `JWT_SECRET` (conforme os arquivos de configuração e o guia de teste local).
4. Na pasta `backend`, execute os comandos:

   **Linux/macOS:**
   ```bash
   ./mvnw clean test
   ./mvnw spring-boot:run
   ```

   **Windows (PowerShell):**
   ```powershell
   .\mvnw.cmd clean test
   .\mvnw.cmd spring-boot:run
   ```

5. Abra `http://localhost:8081/` para a tela principal. As telas de administração e entregador dependem das permissões de cada conta.

**Nunca aponte** os testes com `create-drop` para o banco Aiven utilizado por uma loja real. Para o fluxo local detalhado, consulte [COMECE_AQUI_TESTE_LOCAL_CORRIGIDO.md](COMECE_AQUI_TESTE_LOCAL_CORRIGIDO.md).

## Testes e validação

- O ZIP recebido em **18/11/2026** contém relatórios JUnit de **118 casos registrados: 117 aprovados, nenhum erro/falha e 1 ignorado**, em 26 arquivos XML. Este é um resultado **histórico incluído no ZIP**, não uma execução recente.
- Em **18/11/2026**, a sintaxe dos **8 arquivos JavaScript** foi verificada com `node --check`: **todos aprovados**.
- A compilação Maven **não pôde ser repetida no ambiente de análise** porque o Maven Wrapper não conseguiu baixar a distribuição; o CI deve confirmar `BUILD SUCCESS` na branch atual.
- Pagamentos, reembolsos e notificações **reais** ainda exigem homologação ponta a ponta com ambiente HTTPS, banco de testes e credenciais de teste.

O workflow [.github/workflows/validacao-chama-delivery.yml](.github/workflows/validacao-chama-delivery.yml) executa testes com Java 21, MySQL 8.4 descartável, checagem JS e empacotamento.

Leia também [VALIDACAO_PORTFOLIO_2026-11-18.md](VALIDACAO_PORTFOLIO_2026-11-18.md) e [CHECKLIST_PORTFOLIO_E_LANCAMENTO.md](CHECKLIST_PORTFOLIO_E_LANCAMENTO.md).

## Estrutura do repositório

```text
backend/
  src/main/java/com/chamadelivery/backend/
    controller/  dto/  model/  repository/  service/  config/
  src/main/resources/static/     # interface web
  src/test/                      # testes Java
  Dockerfile
  pom.xml
.github/workflows/                 # CI
migrations/                        # exemplos de evolução do banco, sujeitos a revisão
scripts/                           # suporte a testes locais
```

## Apresentação e demonstração

O roteiro de vídeo, ordem de captura das telas e uma descrição pronta para portfólio/LinkedIn estão em [APRESENTACAO_PORTFOLIO.md](APRESENTACAO_PORTFOLIO.md).

**Recomendação para demonstração:** utilizar contas, pedidos e dados fictícios. Não exibir tokens, dados pessoais, credenciais, banco de produção nem logs contendo dados sensíveis.

## Próximos passos

- Rodar e conferir o workflow de validação na versão publicada no GitHub.
- Validar manualmente os três perfis de usuário em banco de homologação isolado.
- Homologar Mercado Pago (aprovação, rejeição, pendência, webhook, duplicidades e reembolso) antes de qualquer uso comercial.
- Revisar migrações, backups, monitoramento, privacidade e requisitos locais aplicáveis à venda/entrega de bebidas alcoólicas.

**Projeto para portfólio ≠ serviço comercial homologado.** Para os requisitos de pagamento, siga [MERCADO_PAGO_CHECKLIST_LANCAMENTO.md](MERCADO_PAGO_CHECKLIST_LANCAMENTO.md).
