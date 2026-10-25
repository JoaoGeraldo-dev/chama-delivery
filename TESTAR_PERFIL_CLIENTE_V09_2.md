# Chama Delivery V09.2 — Perfil do cliente

## Atualização

1. Faça backup da pasta do projeto, e das pastas de upload em seu usuário do Windows.
2. Pare o Spring Boot.
3. Extraia `Chama_Delivery_V09_2_Somente_Arquivos.zip`.
4. Copie o conteúdo da pasta `chama-delivery` extraída para dentro da pasta atual `chama-delivery`; substitua os arquivos repetidos.
5. Preserve `.git`, `backend/src/main/resources/application.properties` e seu banco MySQL.
6. Inicie o Spring Boot pelo IntelliJ, abra http://localhost:8081/ e pressione Ctrl + Shift + R.

## Teste (usar uma conta CLIENTE, não ADMIN)

1. Entre como CLIENTE. Exemplo de conta de testes: `cliente.teste@chama.com` / `123456` (somente se ainda existir no seu banco).
2. Clique no seu nome na barra superior: abrirá **Meu perfil** (não desconectará automaticamente).
3. Confira nome e e-mail. Abra **Meus endereços** e **Meus pedidos**.
4. Em **Configurações da conta**, edite o nome e salve; feche/abra o perfil de novo e confira a persistência.
5. Escolha uma imagem JPG ou PNG de até 2 MB. Veja o avatar no perfil e na barra superior. Atualize a página e confira se ele persiste.
6. Clique **Sair da minha conta**. O avatar e dados da conta anterior precisam desaparecer.
7. Entre com outra conta CLIENTE e confira que não recebe o avatar, o nome nem os endereços da conta anterior.
8. Teste o botão de alternar claro/escuro no perfil.
9. A troca de senha é opcional: use apenas uma conta de teste e guarde a nova senha. Depois da troca, a interface exige novo login.

## Segurança e armazenamento

- O endpoint `GET /usuarios/me` retorna somente a conta identificada pelo token JWT atual.
- A foto é retornada por `GET /usuarios/me/foto` somente com token. Não existe URL pública para avatares.
- O servidor lê somente JPG/PNG (até 2 MB), limita dimensões e regrava a miniatura 320×320 como PNG.
- Fotos ficam em: pasta do usuário que executa o servidor / `chama-delivery-uploads/perfis/`.
- **Faça backup das fotos** junto com `chama-delivery-uploads/produtos` e MySQL.
- Nesta versão o e-mail é informativo. Alteração de e-mail exigirá revalidação e atualização da sessão.
- A alteração de senha exige a senha atual, mas a invalidação de JWTs anteriores ainda precisa ser adicionada antes de produção.
- Não há alteração de esquema MySQL nessa atualização.

## Validação disponível neste pacote

- Sintaxe do JavaScript verificada com Node.
- IDs HTML únicos e referências de elementos JavaScript presentes no HTML.
- Navegação do perfil testada em navegador simulado sem servidor real.
- Modos branco/preto e versão mobile visualmente conferidos.
- **Não foi possível compilar as classes com Maven nem testar persistência no MySQL neste ambiente.**
