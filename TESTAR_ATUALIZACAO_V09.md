# Chama Delivery V09 — Produtos, fotos e estoque

## O que mudou

- Painel ADMIN: seção **Produtos e estoque**, com busca, cadastro, edição, ativação/desativação, categorias e movimentos de estoque.
- As fotos de produtos podem ser enviadas como JPG ou PNG (até 3 MB) ou informadas por URL HTTPS.
- Fotos enviadas ficam em `USER_HOME/chama-delivery-uploads/produtos` **fora da pasta do projeto**. É essencial fazer backup dessa pasta junto com o banco, pois a URL fica no MySQL e o arquivo na pasta indicada.
- A loja segue consumindo `GET /produtos`; produtos desativados não aparecem nela, mas continuam registrados e aparecem no ADMIN.
- Produtos marcados como alcoólicos continuam restritos aos menores. **Confirme sempre a classificação real do produto.**
- Alterar preço, nome ou foto não atualiza quantidades. A gestão de estoque possui botões de acréscimo/redução com travas no backend para evitar sobrescrever compras simultâneas.
- Os arquivos de fotos enviados são públicos para exibição na loja; não envie documentos pessoais nem arquivos sensíveis.

## Atualizar seu projeto

1. Pare o Spring Boot no IntelliJ.
2. **Faça cópia de segurança** da pasta `chama-delivery`, do banco `chama_delivery` (via seu método de backup habitual) e, caso exista, da pasta de fotos descrita acima.
3. Extraia `Chama_Delivery_V09_Somente_Arquivos.zip` e copie **o conteúdo da pasta `chama-delivery` extraída** para dentro do projeto atual. Confirme a substituição de arquivos iguais.
4. Não apague a pasta `.git` e não substitua o seu `backend/src/main/resources/application.properties` com configurações de conexão e segredos. Este ZIP não inclui esse arquivo.
5. Inicie o MySQL e `BackendApplication` pelo IntelliJ. O banco existente é preservado; a coluna `imagemUrl` suporta até 500 caracteres após a atualização de schema, quando `ddl-auto=update` estiver configurado.
6. Acesse `http://localhost:8081/admin.html` e atualize a página com `Ctrl + Shift + R`.

## Login de testes ADMIN

- E-mail: `admin@chama.com`
- Senha: `123456`

**Apenas para desenvolvimento.** Se essas credenciais tiverem sido alteradas, use a senha atual cadastrada.

## Teste passo a passo

1. Abra **Produtos e estoque** na página ADMIN. Confirme que aparecem as bebidas existentes (por exemplo Heineken e Skol), sem perder os registros anteriores.
2. Em **Nova categoria**, cadastre `Refrigerantes` apenas se ela ainda não existir.
3. Cadastre um produto de teste `Refrigerante Teste 350ml`, categoria `Refrigerantes`, preço `5.90`, estoque `3`, `Possui álcool? = Não` e `Ativo` marcado.
4. Escolha uma foto JPG ou PNG de até 3 MB. Aguarde a mensagem de foto enviada e **depois clique em Cadastrar produto**. (O upload isolado não cadastra o produto.)
5. Abra a loja: `http://localhost:8081/`, atualize com `Ctrl + Shift + R`, e confirme o produto, o preço, a foto e a categoria.
6. Na ADMIN, clique em **Editar**, altere o preço para `6.50` e salve. Confirme que a quantidade permanece `3`.
7. Na lista de produtos, escolha quantidade `2` e aperte `+`: o estoque passa a `5`. Escolha `1` e aperte `−`: após confirmar, o estoque passa a `4`.
8. Em **Editar**, desmarque `Produto ativo na loja` e salve. Ele deve sumir da loja, mas permanecer listado no ADMIN (com **Mostrar inativos** marcado).
9. Teste tema branco e preto e verifique se as telas de pedidos e motoboys continuam acessíveis.
10. Teste a classificação de idade com uma conta de menor fictícia: o refrigerante **sem álcool** pode aparecer e bebidas **alcoólicas** não devem aparecer nem ser aceitas no checkout. O bloqueio efetivo é no backend.

**Não crie pedidos reais nem envie informações pessoais nos testes.** O upload grava arquivos permanentemente. A alteração de estoque impacta a quantidade usada nos pedidos locais.

## Segurança, limites e pendências

- API ADMIN protegida por JWT e papel `ADMIN`. A foto é conferida pelo servidor, limitada a JPG/PNG, 3 MB e 10 megapixels, reprocessada antes de ser salva.
- As fotos enviadas são servidas publicamente em `/media/produtos/UUID.png` ou `.jpg`. O servidor precisa ter permissão de gravação na pasta do usuário.
- `ProdutoService.atualizarDetalhes` usa transação e lock e **não altera o estoque** a partir do formulário. Também alteramos o antigo `PUT /produtos/{id}` para deixar de sobrescrever estoque; agora ajuste quantidades pelos endpoints de estoque. O estoque incremental usa lock pessimista.
- Ainda faltam teste de integração **real** com seu MySQL, backup e migrações formais, relatórios, homologação de pagamentos Pix, segurança geral e implantação de produção.
- Fotos sem produto associado (envio interrompido antes de salvar) precisarão de uma rotina de limpeza futura. Não exclua fotos diretamente enquanto houver produtos referenciando-as.
- URLs externas de fotos podem deixar de funcionar; prefira arquivos enviados ao servidor, com direitos de uso.
- Esta V09 é **para testes locais** e não está liberada para vendas reais.
