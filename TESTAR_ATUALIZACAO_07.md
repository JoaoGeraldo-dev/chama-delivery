# Chama Delivery — V07: Motoboys e lista de pedidos cancelados

## O que mudou

- Papel JWT `ENTREGADOR`, criado **somente pelo ADMIN**.
- ADMIN cadastra e lista motoboys, e atribui pedidos `CONFIRMADO` ou `EM_PREPARO` com endereço.
- Motoboy acessa `/motoboy.html` no celular, vê apenas entregas atribuídas a ele, abre Google Maps/Waze e confirma a entrega.
- O pedido só pode passar a `SAIU_PARA_ENTREGA` após atribuição a um motoboy e com endereço. A conclusão `ENTREGUE` é feita **apenas pelo motoboy responsável**.
- Para pedidos com álcool, o backend exige o registro explícito de conferência de documento e maioridade na entrega. **É uma confirmação humana, não um mecanismo automático de prova de idade.**
- **Pedidos `CANCELADO` deixam de aparecer automaticamente na lista principal do ADMIN**, inclusive após F5. Marque **Ver cancelados (histórico)** para consultá-los. Não excluímos registros no banco, para preservar histórico e garantir rastreabilidade da devolução de estoque.
- A identidade visual preta sólida e a integração de pedidos/endereço/frete permanecem.

## Antes de atualizar

1. Feche o Spring Boot e **faça backup** da pasta `chama-delivery` e do banco MySQL `chama_delivery` (use sua ferramenta habitual, não precisa ser phpMyAdmin).
2. **Recomendado:** extraia o ZIP completo em **uma nova pasta**, antes de substituir. Há migração de novas colunas em `pedidos` e a ampliação do enum `role` dos usuários.
3. Para atualização por cima: copie o conteúdo de `chama-delivery` dentro da pasta atual, substituindo os repetidos. **Não exclua `.git` nem `application.properties`**. Não publique `application.properties` com segredos no GitHub.
4. Inicie o MySQL e rode `BackendApplication` no IntelliJ. Confirme `Started BackendApplication`.
5. Abra as páginas e use `Ctrl + Shift + R` se o navegador mostrar arquivos antigos.

**Banco:** a configuração de desenvolvimento anterior usa `spring.jpa.hibernate.ddl-auto=update`, que pode incluir colunas novas. Se tiver sido alterada ou se houver erro no schema/ENUM `role`, **não apague nem recrie as tabelas**; envie o erro do console para avaliarmos a migração correta. Antes de produção, usaremos migrações versionadas.

## Testar passo a passo

### 1. Painel ADMIN

- Abra: `http://localhost:8081/admin.html`
- Dados de teste já usados na conversa: e-mail `admin@chama.com`, senha `123456`. Troque essas credenciais antes de qualquer publicação.
- Em **Motoboys da adega**, cadastre um motoboy de TESTE com nome, e-mail que não exista e **senha de pelo menos 8 caracteres**. Exemplo de login *que só passará a existir depois que você cadastrá-lo*: `motoboy.teste@chama.com` / `Teste12345`.
- Verifique se ele aparece na listagem.

### 2. Atribuir um pedido

- Use um pedido com endereço que esteja em `CONFIRMADO` ou `EM_PREPARO` (por exemplo o #6, se ainda estiver disponível e com esses dados no seu banco).
- Na caixa do pedido, selecione o motoboy criado e clique **Atribuir**.
- Se o pedido estiver `CONFIRMADO`, avance para `EM_PREPARO`, depois `SAIU_PARA_ENTREGA`.
- Sem atribuir motoboy, tentar avançar para `SAIU_PARA_ENTREGA` deve ser recusado pelo backend.

### 3. Tela do motoboy

- Em outra aba ou navegador: `http://localhost:8081/motoboy.html`
- Entre com o **e-mail e a senha que você acabou de cadastrar no painel ADMIN** (não use a senha do ADMIN).
- O pedido atribuído deve aparecer, com endereço e botões **Abrir Google Maps** e **Abrir Waze**.
- Em `SAIU_PARA_ENTREGA`, clique **Confirmar entrega**. Se houver álcool, marque antes que conferiu o documento e a maioridade do destinatário. O backend recusará a confirmação sem isso.
- Verifique se o status passou para `ENTREGUE` no painel ADMIN. Não existe entrega real nem localização ao vivo neste teste.

### 4. Limpeza visual dos cancelados

- Crie um **pedido de teste diferente**, com endereço, ou escolha um pedido ainda cancelável que não esteja em `ENTREGUE`.
- No painel ADMIN, clique em **Cancelar pedido**.
- Ele deve sumir da lista principal. Pressione `F5`: continuará oculto.
- Marque **Ver cancelados (histórico)**: o pedido deve aparecer como `CANCELADO`.
- Desmarque: o pedido deve sumir novamente. Ele **não é excluído do banco**.
- Confira o estoque caso tenha produtos cancelados; essa devolução já fazia parte da V06.

## APIs novas (JWT exigido)

- `GET /admin/motoboys` — ADMIN lista motoboys.
- `POST /admin/motoboys` — ADMIN cadastra entregador `{ "nome": "...", "email": "...", "senha": "..." }`.
- `PUT /admin/motoboys/pedidos/{id}` — ADMIN atribui `{ "entregadorId": 10 }`.
- `GET /entregador/pedidos` — ENTREGADOR consulta somente as próprias entregas não canceladas.
- `POST /entregador/pedidos/{id}/confirmar-entrega` — ENTREGADOR confirma `{ "documentoEIdadeConferidos": true }` (obrigatório para álcool).
- `GET /admin/pedidos` continua retornando todos os status (incluindo cancelados), para preservar o histórico. O filtro padrão é visual no painel.

## Validação feita neste ambiente

- JavaScript `admin.js`, `motoboy.js`: checagem de sintaxe com `node --check`.
- Testes isolados do JavaScript: cancelados ocultos por padrão, histórico visível sob demanda, tela do entregador com rota e conferência de maioridade.
- HTMLs: ausência de IDs duplicados.
- Testes unitários Java adicionados em `MotoboyServiceTest.java` para permissões e conclusão de entrega.
- **Não foi possível compilar/testar Java com Maven neste ambiente**, pois o wrapper não conseguiu baixar a distribuição do Maven. As regras de API e o banco devem ser testados no seu IntelliJ/MySQL antes de classificar a V07 como validada.

## Pendências antes da operação comercial

Pagamento/checkout, fotos reais, painel completo de produtos/estoque, regras de horário, segurança e LGPD, documentação/checagem efetiva de idade, cancelamentos durante entregas, notificações, testes de concorrência e desempenho, deploy HTTPS, credenciais/segredos de produção, backup e monitoramento. Os links Google Maps/Waze fazem busca por texto e devem ser conferidos pelo entregador antes de iniciar a viagem.
