# Chama Delivery — apresentação para o portfólio

## Descrição curta (GitHub, currículo ou LinkedIn)

**Chama Delivery** é um MVP full-stack de delivery de bebidas desenvolvido com Java 21, Spring Boot, Spring Security, MySQL e HTML/CSS/JavaScript. O sistema reúne experiências de cliente, administração e entregador; oferece controle de catálogo, carrinho, frete por zona, pedidos, estoque, acompanhamento de entregas e área financeira. O projeto também explora autenticação JWT, regras de autorização, idempotência e integração de pagamentos em ambiente de homologação. O desenvolvimento é acompanhado por testes automatizados e workflow de integração contínua no GitHub Actions.

**Status para divulgação:** projeto de portfólio, MVP em homologação; não afirmar que aceita pagamentos reais ou que já está em operação comercial.

## Roteiro de demonstração (90 segundos)

**00:00–00:12 — A proposta:** “Desenvolvi o Chama Delivery para praticar o ciclo completo de uma aplicação: interface, API, banco de dados e regras de negócio.”

**00:12–00:35 — Cliente:** mostrar catálogo, busca, carrinho, endereço, valor do frete e criação de pedido com **dados fictícios**.

**00:35–00:56 — Administração:** abrir painel de pedidos, editar produto/estoque, mostrar uma atualização de status e a área financeira.

**00:56–01:10 — Entregador:** abrir conta de entregador com uma entrega atribuída e mostrar o fluxo de confirmação.

**01:10–01:22 — Engenharia:** mostrar rapidamente estrutura Spring Boot, testes automatizados, GitHub Actions e explicar a separação de permissões e validações no backend.

**01:22–01:30 — Estado atual:** “O MVP está em homologação. Ainda estou validando pagamentos e o ambiente de produção antes de qualquer uso comercial.”

## Capturas recomendadas

1. Tela inicial/catálogo: `backend/src/main/resources/static/index.html`.
2. Painel central do ADMIN: `admin.html`.
3. Pedidos: `admin-pedidos.html`.
4. Produtos/estoque: `admin-produtos.html`.
5. Financeiro: `admin-financeiro.html`.
6. Entregador: `motoboy.html`.

Capturar **a aplicação executando**, não apenas o HTML aberto como arquivo local. Esconder dados pessoais e evitar demonstrar pagamentos reais. Um GIF curto ou imagens adicionadas a `docs/imagens/` poderão ser incorporados ao README depois de capturados.

## Frase de resumo para currículo

**Chama Delivery (projeto full-stack)** — desenvolvimento de aplicação de delivery com Java 21, Spring Boot, MySQL, Spring Security/JWT, frontend HTML/CSS/JS, integração de pagamentos em homologação, gestão de estoque/pedidos/entregas e automação de testes com GitHub Actions.
