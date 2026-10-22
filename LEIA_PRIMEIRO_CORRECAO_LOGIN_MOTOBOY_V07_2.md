# Chama Delivery V07.2 — Redirecionamento automático do ENTREGADOR

## Problema

O login em `/` aceitava uma conta com role `ENTREGADOR`, mas permanecia na loja.
A página `/motoboy.html` salva o token em outra chave de sessionStorage e não encontrava
uma sessão iniciada na loja.

## Mudanças

- Em `assets/app.js`, ao autenticar um ENTREGADOR, transfere o JWT para a chave de
  sessão exclusiva de `/motoboy.html`, remove a sessão anterior da loja e redireciona.
- Uma sessão de ENTREGADOR criada antes da correção também é encaminhada ao recarregar `/`.
- Em `index.html`, atualiza a versão da URL do JavaScript para evitar cache antigo.
- Nenhuma classe Java ou tabela MySQL foi modificada.

## Atualização

1. Pare o backend. Faça cópia da pasta do projeto.
2. Extraia o ZIP e copie o conteúdo de `chama-delivery` para dentro da sua pasta
   `chama-delivery`, substituindo os dois arquivos alterados. Não remova `.git` nem
   `application.properties`.
3. Inicie o Spring Boot e abra `http://localhost:8081/`.
4. Faça login com o e-mail e a senha do ENTREGADOR cadastrados pelo ADMIN.
   Deve abrir `http://localhost:8081/motoboy.html` automaticamente.
5. Confira também que logins CLIENTE continuam na loja e que não há endereços
   vazados entre contas.

Importante: acesso às APIs de entregador é limitado no backend por role ENTREGADOR.
O token continua restrito à sessão do navegador; não o envie pelo WhatsApp nem pelo GitHub.
Esta correção passou por testes locais simulados e sintaxe JS; requer validação integrada
no navegador do usuário com Spring Boot + MySQL.
