# Chama Delivery V09.4 — Segurança da conta ADMIN

## O que mudou

- Página `/admin-conta.html` na Central Administrativa: nome, e-mail, troca de senha.
- Exige a senha atual; nova senha ADMIN exige >=12 caracteres, letras e números (no máximo 72 bytes UTF-8 por causa do BCrypt).
- JWT contém `versaoSessao`, também verificada contra a coluna `usuarios.sessao_versao` a cada requisição autenticada.
- Trocar a senha gera uma nova versão: tokens antigos são recusados pelo backend com HTTP 401, inclusive em outras abas/dispositivos.
- Na **primeira publicação da V09.4**, todos os tokens emitidos por versões anteriores deixarão de funcionar. Faça login novamente.
- Hibernate `ddl-auto=update` usado apenas no ambiente de testes adiciona `sessao_versao` automaticamente. Faça backup da Aiven antes do deploy.

## Passos para atualizar com GitHub Desktop

1. Salve backup da pasta do projeto e do banco de testes na Aiven.
2. Extraia `Chama_Delivery_V09_4_Somente_Arquivos.zip`.
3. Copie o conteúdo **de dentro da pasta `chama-delivery`** para dentro da pasta `chama-delivery` do seu GitHub, substituindo os arquivos existentes. NÃO substitua/apague `.git` nem `application.properties`.
4. Inicie o IntelliJ e teste no localhost:8081 com sua conta ADMIN.
5. Abra **GitHub Desktop**, selecione o repositório `chama-delivery` e abra a aba **Changes**. Leia a lista de arquivos; ela não deve conter `.env`, senhas ou backups `.sql` com usuários. Se aparecer algum segredo, não faça o commit.
6. No campo **Summary**, digite `feat: V09.4 seguranca da conta admin`; no Description, opcionalmente `Troca de senha, sessao revogavel e pagina Minha conta`.
7. Clique **Commit to main** (isto cria uma versão no Git LOCAL, não publica o site).
8. Clique **Push origin** (isto envia para GitHub). O Render pode fazer deploy automático se **Auto-Deploy** estiver ativado.
9. No Render, abra `chama-delivery-teste` → Deploys. Se Auto-Deploy estiver desligado, clique **Manual Deploy → Deploy latest commit**.
10. Só teste o novo login quando status for **Live**. Entre em ADMIN → Minha conta, altere a senha e confira que a antiga não funciona mais.

## Importante

- Não precisa importar o banco MySQL de novo. `spring.jpa.hibernate.ddl-auto=update` em ambiente de homologação deve acrescentar somente a coluna `sessao_versao`; confira nos logs, sem apagar tabelas. Para uma loja real use migrações explícitas e backup.
- O Render Free reinicia o aplicativo a cada deploy; fotos locais podem desaparecer. Continue usando URLs HTTPS do Cloudinary para fotos de produtos.
- Troque a senha antiga antes de compartilhar o link com terceiros e jamais divulgue novas senhas nesta conversa.
- O endpoint `/usuarios/me/senha` protege também contas CLIENTE/ENTREGADOR; o ADMIN recebe regras mais fortes.
- Esta atualização não substitui MFA, recuperação por e-mail, rate limiting, auditoria e homologação dos pagamentos. Continue usando apenas ambiente de testes.

## Testes

1. Antes da mudança, abra dois navegadores com ADMIN (ou duas abas separadas).
2. No primeiro navegador, altere a senha pelo painel `/admin-conta.html`.
3. Confira que o painel pede login novamente.
4. No segundo navegador, tente acessar Pedidos: token antigo deve receber 401 e pedir login.
5. Confira que senha antiga falha; senha nova permite entrar.
6. Confira que cliente, motoboy, estoque, fotos externas e pedidos continuam funcionando.
