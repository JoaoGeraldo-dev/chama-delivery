# Chama Delivery — V09.3 — Sugestões de busca

## O que muda
Ao começar a digitar na caixa de busca, aparece um menu diretamente abaixo com até 6 produtos correspondentes, foto, categoria, disponibilidade e preço. As sugestões usam os produtos já recebidos da API `/produtos`, sem novas requisições.

- Pesquisas sem acento também encontram produtos com acento: `guarana` encontra `Guaraná`.
- Clique/toque em uma sugestão: filtra o catálogo e rola até o produto.
- Teclado: `↑`, `↓` navegam; `Enter` seleciona; `Esc` fecha.
- Clicar fora ou limpar a busca fecha a lista.
- Conta menor de 18 anos não recebe sugestões de produtos com álcool.
- Produtos esgotados continuam aparecendo identificados como `Esgotado`.

## Como atualizar um projeto existente V09.2
1. Faça backup da pasta atual.
2. Pare o Spring Boot no IntelliJ.
3. Extraia `Chama_Delivery_V09_3_Somente_Arquivos.zip`.
4. Copie o CONTEÚDO da pasta `chama-delivery` extraída para dentro de sua pasta `chama-delivery`, substituindo arquivos repetidos.
5. Preserve `.git` e `backend/src/main/resources/application.properties`.
6. Inicie o Spring Boot e faça recarregamento completo (`Ctrl+Shift+R`).

## O que testar
1. Na loja, pesquise `guarana` — deve aparecer Guaraná Antarctica em uma lista logo abaixo do campo (se o produto estiver cadastrado/ativo).
2. Clique no produto da lista — a página deve mostrar o catálogo filtrado e rolar até ele.
3. Pesquise `long` e veja várias opções; use `↓` e `Enter`.
4. Teste no celular e nos dois temas.
5. Limpe o campo e clique fora: a lista deve desaparecer.
6. Se entrar com conta menor de 18 anos, não devem aparecer sugestões de produtos com álcool.

**Nenhuma alteração de banco de dados é necessária.** Esta V09.3 modifica apenas `index.html`, `assets/app.js` e adiciona `assets/search-suggestions.css`.

### Validações feitas fora do seu ambiente
Verificação sintática de JavaScript com Node.js e testes de navegador isolados com dados de demonstração, incluindo clique, teclado, temas e acentos. Testes reais com seu Spring Boot/MySQL ainda precisam ser executados no computador local.
