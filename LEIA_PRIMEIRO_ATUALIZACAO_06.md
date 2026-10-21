# Chama Delivery — Atualização 06 (projeto completo)

Esta versão parte da **versão consolidada 05**, preservando os endpoints de endereço, regiões, frete, pedidos e painel administrativo, e tornando o cadastro de endereço **visível na página inicial**.

## Como atualizar sem perder nada

1. **Não apague a pasta atual.** Feche o IntelliJ e faça uma cópia da sua pasta `chama-delivery`.
2. Faça uma cópia de segurança do MySQL (`chama_delivery`) antes de iniciar código que pode alterar tabelas; o banco fica fora da pasta do projeto. Não é obrigatório utilizar phpMyAdmin para isso: use a ferramenta com a qual você já administra o MySQL, ou solicite ajuda antes de iniciar se ainda não tiver backup.
3. Extraia `Chama_Delivery_Projeto_Completo_V06.zip`. Dentro há uma pasta `chama-delivery`.
4. **Abra a pasta `chama-delivery` extraída** e copie o conteúdo de dentro dela (`backend`, arquivos `.md`, etc.).
5. **Cole dentro da sua pasta `chama-delivery` já existente**, aceitando `Substituir arquivos no destino` quando solicitado. **Não apague** a pasta antiga primeiro nem substitua sua pasta por um diretório vazio: assim permanecem `.git` e o arquivo local `backend/src/main/resources/application.properties`.
6. Verifique que seu `backend/src/main/resources/application.properties` ainda existe e contém suas próprias configurações. O arquivo não vem no ZIP (por segurança).
7. Ligue o serviço MySQL usado pelo projeto; abra o projeto atualizado no IntelliJ e inicie `BackendApplication`.
8. Abra `http://localhost:8081/` no Chrome e pressione `Ctrl + Shift + R` se ele mostrar conteúdo antigo. O rodapé precisa indicar **Interface V06**.

## Como testar cadastro de endereço e frete

A. No `http://localhost:8081/admin.html`, entre como ADMIN e cadastre uma **região atendida** com bairro, cidade, UF, taxa e Ativo marcado; exemplo fictício para teste: `Centro`, `Cidade Teste`, `MG`, `5.00`. Você não precisa usar o phpMyAdmin para cadastrar uma região.

B. Abra `http://localhost:8081/` e clique em **Cadastrar endereço** (botão visível abaixo do banner). Se não estiver autenticado, a tela pedirá login e depois abrirá a tela **Endereço e frete**.

C. Clique em **+ Cadastrar novo endereço** ou em **+ Adicionar um endereço**. Digite um endereço de teste cujo `bairro`, `cidade` e `UF` coincidam com a região cadastrada pelo ADMIN. Ex.: `Rua das Flores`, `120`, `Centro`, `Cidade Teste`, `MG`, `37100-000`. Salve.

D. A tela deverá mostrar a taxa cadastrada. Se retornar **bairro não atendido**, confira se o ADMIN cadastrou a região ativa com bairro, cidade e UF correspondentes.

E. Opcional: acrescente um produto ao carrinho, clique em **Escolher endereço e calcular frete**, selecione o endereço e observe **subtotal + frete**. **Confirmar pedido de teste** cria um registro local e reduz estoque — somente clique uma vez se quiser fazer esse teste. **Não há pagamento.**

## O que foi implementado nesta atualização

- Cartão **Seu endereço de entrega** claramente visível na página inicial (desktop e celular).
- Botão **Cadastrar endereço** direto, sem precisar de produto no carrinho.
- Modal com botão explícito **+ Cadastrar novo endereço**, formulário e escolha de endereços.
- Integração existente da versão 05 preservada: `GET/POST /enderecos`, `GET /entrega/cotacao`, `GET/POST/PUT /admin/entrega/zonas`, `/pedidos/checkout-teste`.
- Visual preto sólido/laranja preservado e arquivos web versionados `?v=06` para reduzir cache antigo.
- Identificação **Interface V06** no rodapé para você confirmar que os arquivos novos foram carregados.

## Estado dos testes

- ✅ Checagem de sintaxe do JavaScript via Node.js.
- ✅ Checagem estrutural de HTML (IDs únicos, botões e formulários presentes) e correspondência dos endpoints no código Java.
- ⏳ Teste ponta-a-ponta com Spring Boot + MySQL no seu PC **ainda necessário**.
- ⏳ Compilação Maven completa **não verificada neste ambiente**, por falta das dependências Maven instaladas.
- ⏳ Execução no navegador automatizado **bloqueada por restrições de abertura de páginas locais** neste ambiente.

**Não publique esta versão para vendas reais.** Falta checkout comercial, pagamentos, verificação efetiva de maioridade, testes de concorrência e segurança, hospedagem e demais etapas de homologação.
