# Chama Delivery V06.2 — Menores podem comprar somente produtos sem álcool

## Mudança
- A página continua sem popup +18 ao abrir.
- Cadastro **aceita menores de 18 anos** com data de nascimento válida, além de adultos.
- Menores autenticados veem apenas bebidas classificadas como **sem álcool** no catálogo e não conseguem comprar bebidas alcoólicas.
- Adultos autenticados podem comprar produtos de ambas as categorias.
- O **backend verifica cada item** antes de criar pedidos, inclusive por Postman/API. Carrinhos mistos são recusados para menores.
- Conta antiga sem data pode comprar produtos sem álcool. Se tentar produto restrito, deve fornecer a data para validá-la.

## Como os produtos são classificados
- Produto ganhou campo **alcoolico** (Boolean, anulável para preservar produtos antigos).
- No `POST /produtos` o ADMIN deve informar `"alcoolico": false` para água, suco e refrigerante. Se omitir, o novo produto fica restrito por segurança.
- No `PUT /produtos/{id}` é possível marcar `"alcoolico": true` ou `false` (além dos demais campos obrigatórios). Se o campo for omitido, mantém a marcação existente.
- Para itens antigos sem esse campo, apenas categorias conhecidas (Refrigerantes, Sucos, Águas, Energéticos, etc.) são consideradas não alcoólicas. Cervejas, Destilados, Vinhos, Combos e categorias desconhecidas continuam restritas.
- O backend envia `restritoMaioridade` no JSON do produto. O frontend também oculta itens restritos de contas menores.
- Conferir manualmente TODOS os produtos existentes antes da inauguração. Ex.: cerveja sem álcool exige `alcoolico: false`; combo com álcool exige `alcoolico: true`.

## Testes sugeridos
1. Faça backup do projeto e do MySQL `chama_delivery` antes de atualizar.
2. Pare o Spring Boot, copie os arquivos do ZIP dentro do projeto, religue MySQL + Spring Boot e atualize o navegador com Ctrl+Shift+R. Confira V06.2.
3. Cadastre CLIENTE **menor**, com email fictício novo, senha de teste de 8+ caracteres e nascimento (ex.: 2010-01-01). Deve cadastrar e entrar.
4. No cadastro menor, bebidas alcoólicas devem desaparecer do catálogo; refrigerantes/sucos/água continuam visíveis se existirem no **banco MySQL**. Lembre: itens da demo que não existem no banco não aparecem.
5. Para testar uma compra sem álcool, crie um produto real sem álcool, indicando `alcoolico:false`, se ainda não houver. Use endereço atendido, calcule frete, e teste pedido local. **O teste altera estoque.**
6. Confirme que o backend responde HTTP 403 para `POST /pedidos` ou `/pedidos/checkout-teste` contendo produto alcoólico com JWT do menor. Também verifique carrinho misto.
7. Faça login em uma conta adulta e confirme que cerveja continua disponível.
8. Confirme que uma data futura ou com mais de 120 anos é rejeitada, e que o dia do aniversário de 18 anos libera o pedido.
9. Antes de qualquer commit, confirme que `.gitignore` não inclua acidentalmente configurações sensíveis; não envie `application.properties` com senha/chave JWT.

## Importante
- Verificação da idade por data autodeclarada não comprova identidade; para venda real de álcool será necessário mecanismo de verificação robusto e conferência do destinatário pelo entregador, com orientação jurídica adequada.
- O sistema é experimental. Idade e catálogo são dados pessoais/de menor; aplique minimização e medidas de segurança na produção.
- A classificação legada por categoria serve apenas como migração conservadora: marque explicitamente `alcoolico` em todos os produtos reais antes de abrir.
- Não substitui homologação de ponta a ponta com Spring Boot e MySQL do seu PC.
