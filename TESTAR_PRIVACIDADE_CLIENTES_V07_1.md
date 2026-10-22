# Chama Delivery V07.1 — Privacidade entre contas

## O que foi ajustado

- Endereços continuam associados ao `usuario_id` de quem os cadastrou; a API usa o usuário autenticado, não um ID informado no navegador.
- Ao **sair da conta** ou **entrar em outra conta**, endereço escolhido, lista de endereços, frete e pedidos exibidos são limpos da interface.
- Requisições antigas (endereços, frete, pedidos e gravação de endereço) não podem colocar informações da conta anterior na nova tela.
- Carrinho da sessão anterior também é apagado ao sair, para não mostrar as compras do outro usuário.
- Respostas `GET /enderecos` e `GET /entrega/cotacao` usam `Cache-Control: no-store`.
- Foi incluído o teste automatizado `EnderecoIsolamentoTest.java` para as regras de acesso no serviço.

## Instalação sobre a V07

1. Faça uma cópia da pasta atual `chama-delivery`.
2. Pare o backend no IntelliJ.
3. Extraia **Chama_Delivery_V07_1_Somente_Arquivos.zip**.
4. Abra a pasta `chama-delivery` extraída e copie seu conteúdo para a pasta original do projeto, **substituindo arquivos do mesmo nome**.
5. Não apague a pasta `.git` nem `application.properties`; este pacote não substitui esses arquivos.
6. Inicie MySQL e Spring Boot novamente.
7. No Chrome, use `Ctrl + Shift + R` para carregar o novo JavaScript.

**Não há SQL nem alteração de estrutura do banco nessa correção.**

## Teste com duas contas

1. Faça login como **Cliente A**. Abra **Gerenciar endereços** e confira a lista. Anote apenas quantos endereços aparecem.
2. Saia da conta no menu de usuário. O endereço mostrado no topo deve desaparecer.
3. Entre como **Cliente B**, diferente de A. Abra **Gerenciar endereços**.
4. Os endereços cadastrados por A **não devem aparecer**. Se B não cadastrou endereços, verá a lista vazia.
5. Crie um endereço fictício de B. Saia, entre de novo como A: o endereço de B também não poderá aparecer em A.
6. Opcional (teste de API com Postman): com token de B, tentar excluir `DELETE /enderecos/{id_de_A}` deve retornar `404`. Não tente com dados reais de clientes.

## Segurança e limites

Esta correção foi checada com `node --check`, um teste simulado de troca de duas contas e revisão do código Java. A compilação Maven e os testes contra o seu MySQL **ainda precisam ser executados no seu computador**. Nunca envie dados pessoais reais, senhas ou JWT em prints ou repositório público.
