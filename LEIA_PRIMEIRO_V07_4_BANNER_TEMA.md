# Chama Delivery — V07.4 | Banner nos temas claro e escuro

## O que mudou

- Tema escuro: mantém a arte original `chama-banner.jpg` com fundo preto, sem modificações.
- Tema claro: usa o logo transparente `chama-garrafa.png` + `@chama.delivery` em texto, em fundo branco sólido, sem caixa preta.
- O interruptor continua funcionando como na V07.3 e a preferência permanece no navegador.
- Nenhuma API, classe Java, pedido, frete, login ou tabela foi modificada.

## Como atualizar com o ZIP Somente Arquivos

1. Pare o Spring Boot.
2. Faça uma cópia de segurança da pasta do projeto.
3. Extraia o ZIP de atualização.
4. Copie a pasta `chama-delivery` de dentro do ZIP sobre a sua pasta `chama-delivery`, substituindo os arquivos repetidos (não substitua o projeto por inteiro).
5. Reinicie o Spring Boot e abra `http://localhost:8081/` no navegador.
6. Use o interruptor ao lado de Pedidos para alternar entre claro e escuro.
7. Se ainda vir o banner antigo no tema claro, pressione `Ctrl + Shift + R`.

## Testes recomendados

- No modo escuro, a arte original permanece com fundo preto.
- No modo claro, o banner inteiro é branco e o logo + arroba aparecem sem a caixa preta.
- Alterne entre temas e atualize a página; a escolha deve permanecer.
- Confira também em tela estreita de celular.

## Verificações

Esta é uma correção de HTML e CSS. Não foram alteradas as regras de estoque ou o backend da V07.3. O conteúdo Java/Spring Boot da base continua com as ressalvas de testes de integração já informadas na V07.3.
