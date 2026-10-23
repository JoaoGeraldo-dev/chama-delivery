# Chama Delivery V07.3 — tema claro/escuro e segurança do estoque

## O que mudou

1. Na barra superior da **loja** (`/`) existe um interruptor com sol/lua. Ele alterna fundo preto sólido e fundo branco sólido; a preferência é salva **somente no navegador**, sem associar à conta.
2. Componentes da loja (catálogo, filtros, carrinho, login e endereço) acompanham o modo escolhido. A arte original do banner permanece preta, inclusive no modo claro. **Painel ADMIN e motoboy ainda mantêm o tema escuro** nesta entrega.
3. O backend continua usando `@Transactional` e `PESSIMISTIC_WRITE` para que duas compras não consumam a mesma última unidade.
4. Agora a edição do produto pelo ADMIN também trava a linha do produto ao modificar estoque, evitando sobrescrever a atualização de uma compra simultânea.
5. Um checkout com estoque esgotado retorna HTTP 409 (conflito) e o site atualiza o catálogo e avisa para revisar o carrinho.
6. Incluído `EstoqueConcorrenteIT.java`: **teste de integração opt-in**, que só pode rodar em banco MySQL separado `chama_delivery_teste` e verifica duas compras simultâneas.

## Como atualizar seu projeto

- **Faça uma cópia da pasta e backup do banco** antes de atualizar. Não apague o `.git`.
- Pare o Spring Boot no IntelliJ.
- Extraia `Chama_Delivery_V07_3_Somente_Arquivos.zip`.
- Copie **o conteúdo da pasta `chama-delivery` extraída** para dentro da sua pasta atual `chama-delivery`, aceitando substituir arquivos existentes.
- Não altere nem sobrescreva `backend/src/main/resources/application.properties` (o pacote não o contém).
- Inicie o MySQL e o `BackendApplication` no IntelliJ.
- Abra `http://localhost:8081/` e pressione `Ctrl + Shift + R`.

## Testes que você pode fazer na loja

1. Encontre o interruptor ☀/☾ à direita da barra de pesquisa, antes de **Pedidos**.
2. Clique: o fundo deve ficar **branco**, com textos legíveis e botões laranja. Clique novamente para voltar ao preto.
3. Ative o tema branco, pressione F5; ele deve continuar branco. Teste carrinho e modal de login.
4. Teste o mesmo botão no navegador do celular (ou simulação responsiva do Chrome).
5. Confira que login, pedidos, endereço, frete e painel de motoboy continuam funcionando.
6. **Não é necessário criar pedidos extras** só para verificar o tema.

## Estoque — observação operacional

A API bloqueia a linha do produto até o fim da transação que desconta a quantidade. Dois clientes podem enxergar a última unidade ao mesmo tempo, mas **só um pedido deve ser aceito**; o outro recebe estoque insuficiente (HTTP 409). Isso depende de um banco transacional (MySQL/InnoDB) e precisa ser confirmado no MySQL real.

**Atenção:** não teste a última unidade com dados de produção nem no banco de trabalho principal sem um backup. O teste simultâneo automatizado existe, mas não é executado por padrão.

### Teste automatizado opcional, APENAS no banco descartável

1. Crie um banco novo e **sem dados** chamado `chama_delivery_teste` usando seu gerenciador MySQL. NÃO use o banco `chama_delivery`.
2. No Windows PowerShell, configure as variáveis para esse banco de testes (substitua usuário e senha de teste):

```powershell
$env:CHAMA_TEST_DB_URL="jdbc:mysql://localhost:3306/chama_delivery_teste"
$env:CHAMA_TEST_DB_USER="root"
$env:CHAMA_TEST_DB_PASSWORD="SENHA_DO_MYSQL_DE_TESTE"
```

3. Entre na pasta `backend` e execute `./mvnw.cmd "-Dtest=EstoqueConcorrenteIT" test` ou rode `EstoqueConcorrenteIT` pelo IntelliJ com essas variáveis de ambiente.
4. O teste usa `spring.jpa.hibernate.ddl-auto=create-drop` e **apaga as tabelas do banco de testes**. A classe verifica que uma compra vence, a outra retorna 409 e o estoque final é zero.
5. Depois do teste, remova as três variáveis de ambiente se não for mais utilizá-las.

## Limites desta versão

- **NÃO** foi adicionado pagamento Pix real, QR Code, webhook ou reserva temporária de estoque para Pix; eles pertencem à próxima etapa de checkout.
- Não foi feito teste de MySQL neste ambiente de desenvolvimento. O teste automatizado acima é fornecido para validação na sua máquina.
- O sistema permanece de **testes**, sem cobrança comercial.
