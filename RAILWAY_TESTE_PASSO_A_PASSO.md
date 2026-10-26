# CHAMA DELIVERY — TESTE NO RAILWAY (V09.3)

## Antes de tudo
Esta versão serve para homologação, não para atender clientes reais. A URL do Railway é pública: **não cadastre dados pessoais reais nem use senhas de teste já conhecidas**. Pix real não está habilitado. Use um MySQL NOVO no Railway; não exporte dados pessoais do seu MySQL local.

## 1. Atualizar seu GitHub
Faça backup da pasta chama-delivery e do banco local. Extraia a atualização e copie seu conteúdo por cima do projeto existente, preservando `.git` e `backend/src/main/resources/application.properties` locais. Certifique-se de que o Dockerfile ficou em `backend/Dockerfile` e `backend/src/main/resources/application-railway.properties` foi adicionado. Use GitHub Desktop, revise **Changes** e verifique que NÃO existem arquivos com tokens, senhas ou banco de dados. Faça Commit e Push origin.

## 2. Configurar o projeto Railway
No Railway: New Project > Deploy from GitHub repo, escolha o repositório `chama-delivery`. No serviço da aplicação, Settings > Source > Root Directory: `/backend`.

## 3. Adicionar banco separado
No mesmo projeto Railway clique + New > Database > MySQL. Anote o NOME exato do serviço (exemplo `MySQL`). O banco deve ficar privado; não ative Public Access para ele.

## 4. Variáveis do serviço Java
No Railway selecione o serviço Spring Boot > Variables e adicione:

```
SPRING_DATASOURCE_URL=jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/${{MySQL.MYSQLDATABASE}}
SPRING_DATASOURCE_USERNAME=${{MySQL.MYSQLUSER}}
SPRING_DATASOURCE_PASSWORD=${{MySQL.MYSQLPASSWORD}}
JWT_SECRET=<SEGREDO_ALEATORIO_FORTE>
```

`MySQL` nos valores acima deve ser substituído pelo nome EXATO do serviço do banco, se diferente. Gere um segredo aleatório (48 bytes ou mais); salve SOMENTE no Railway. NÃO cole no GitHub nem compartilhe em imagens.

Como gerar no Windows PowerShell sem programas extras:
```
$b = New-Object byte[] 48
([System.Security.Cryptography.RandomNumberGenerator]::Create()).GetBytes($b)
[Convert]::ToBase64String($b)
```

É normal o `application.properties` local NÃO ser enviado ao GitHub; o arquivo `application-railway.properties` usa as variáveis Railway.

## 5. Fotos persistentes
No serviço Java, crie um Railway Volume e monte em `/data` ANTES de cadastrar imagens pelo painel. A aplicação grava em `/data/chama-delivery-uploads/produtos` e `/data/chama-delivery-uploads/perfis`. Backups do banco não incluem as imagens; o volume também precisa de backup.

## 6. Publicar URL de testes
Depois de clicar em Deploy, confira os logs de implantação: `Started BackendApplication`. No serviço > Settings > Networking > Public Networking > Generate Domain. Abra a URL HTTPS no celular, com Internet do celular (não localhost). Será algo como `https://<nome>.up.railway.app`.

O banco novo estará vazio: o site pode abrir sem produtos e sem ADMIN cadastrado. Isto NÃO significa falha no deploy. Não use credenciais antigas (`admin@chama.com` etc.) no site público; elas não são copiadas para o novo banco. Se for necessário testar catálogo e compras online, precisamos preparar usuários e itens fictícios, com autenticação forte e testes de segurança.

## 7. Depois conectar `chamadelivery.com.br`
Primeiro confirme se o domínio está disponível e registre-o (por exemplo em Registro.br). No Railway escolha Settings > Networking > + Custom Domain e siga os registros DNS apresentados no painel. O domínio é configurado depois; a URL Railway basta para testar agora. Não invente registros DNS antes do Railway fornecê-los.

## Se houver erros
- `Application Failed to Respond`: confira se usa `$PORT` e `0.0.0.0`.
- `Communications link failure`: confira o MySQL e as variáveis de referência no Railway.
- `Could not resolve placeholder 'JWT_SECRET'`: falta a variável do segredo.
- `Failed to build`: veja **Build Logs** e envie só o trecho do erro, sem variáveis privadas.

Não habilite Pix real nem abra as vendas ao público até fazer revisão de segurança, idade, pagamentos, backup e requisitos legais.

Documentação: https://docs.railway.com/guides/spring-boot , https://docs.railway.com/databases/mysql , https://docs.railway.com/networking/domains/working-with-domains .
