# CHAMA DELIVERY — PUBLICAÇÃO DE TESTE NO RENDER (V09.3)

**Uso exclusivo para TESTES.** Não coloque dados reais, senhas antigas do ADMIN, Pix real nem abra pedidos comerciais. O site hospedado terá URL pública. **Não publique `application.properties` nem `.env`.**

## 1. Atualizar o projeto e o GitHub
1. Faça backup do seu projeto e do MySQL local.
2. Extraia `Chama_Delivery_V09_3_Render_Somente_Arquivos.zip`.
3. Copie o conteúdo da pasta `chama-delivery` extraída para a sua pasta `chama-delivery` local e substitua apenas os arquivos repetidos. Preserve sua pasta `.git` e `backend/src/main/resources/application.properties` local; o arquivo pessoal NÃO deve ir para o GitHub.
4. Confirme que apareceram `backend/Dockerfile` e `backend/src/main/resources/application-render.properties`.
5. No GitHub Desktop, REVise os arquivos modificados e confirme que **nenhuma senha, token, chave nem informação pessoal** será enviada; faça `Commit` e `Push origin`.
6. Se ainda não tem um repositório GitHub, crie um repo **privado** e publique a pasta `chama-delivery` no GitHub Desktop; nunca publique a pasta `backend/target/`.

## 2. Criar o serviço web no Render
- Abra https://dashboard.render.com/ e clique em `+ New` → `Web Service` → conecte GitHub e escolha o seu repositório.
- Name: `chama-delivery-teste` (se disponível).
- Branch: a branch que você fez Push (geralmente `main`).
- Root Directory: `backend` (SEM barra inicial).
- Language / Runtime: **Docker** (não Static Site e não apenas Java).
- Dockerfile Path: `Dockerfile` (relativo à Root Directory `backend`), caso o formulário mostre este campo.
- Docker Build Context: `.` (dentro da Root Directory), se existir o campo.
- Build Command e Start Command: NÃO configurar; o Dockerfile faz tudo.
- Health Check Path: `/`, se o campo estiver disponível.
- Instance Type: Free para teste (sujeito aos limites da Render). **O banco MySQL exigirá serviço pago no Render ou uma alternativa externa**.

## 3. Banco MySQL — atenção aos custos
O Render NÃO oferece MySQL gerenciado gratuito. A receita oficial utiliza MySQL em serviço privado com disco persistente (pago). **Leia os preços no painel antes de confirmar a criação**.

Para usar o MySQL no próprio Render, consulte https://render.com/docs/deploy-mysql ou o template https://render.com/templates/mysql .
- Deploy MySQL como `Private Service` com imagem oficial/template MySQL 8 e DISCO persistente no caminho `/var/lib/mysql`.
- Configure no serviço MySQL: `MYSQL_DATABASE=chama_delivery`, `MYSQL_USER=chama_app`, `MYSQL_PASSWORD=<SEGREDO_FORTE>`, `MYSQL_ROOT_PASSWORD=<OUTRO_SEGREDO_FORTE>`.
- Deixe MySQL somente na rede privada; mantenha MySQL e Web Service na MESMA REGIÃO do Render.
- Exemplo de endereço interno do banco: `mysql-chama:3306`. O nome exato virá do seu painel.

No serviço **Web Service** do Chama Delivery, em `Environment`, cadastre **somente lá**:

```
SPRING_DATASOURCE_URL=jdbc:mysql://mysql-chama:3306/chama_delivery?allowPublicKeyRetrieval=true&useSSL=false
SPRING_DATASOURCE_USERNAME=chama_app
SPRING_DATASOURCE_PASSWORD=<A_SENHA_DO_MYSQL>
JWT_SECRET=<SEGREDO_ALEATORIO_COM_PELO_MENOS_32_BYTES>
```

Ajuste `mysql-chama` para o nome/endereço interno real do seu banco. Esta URL desabilita TLS entre componentes; use-a SOMENTE num ambiente de testes isolado em rede privada. Para produção, configurar TLS de banco e credenciais restritas. Você também pode usar MySQL hospedado por outro provedor, de preferência com TLS.

**Para gerar JWT_SECRET no PowerShell do Windows:**

```
$b = New-Object byte[] 48
([System.Security.Cryptography.RandomNumberGenerator]::Create()).GetBytes($b)
[Convert]::ToBase64String($b)
```

Não poste JWT_SECRET ou senhas em prints nem em conversas.

## 4. Fotos: o que acontece no plano Free
A aplicação vai gravar fotos em `/var/data/chama-delivery-uploads/produtos` e `/var/data/chama-delivery-uploads/perfis`.
- SEM disco, o Render apaga essas fotos em reinícios e deploys; no plano Free há desligamento por inatividade e NÃO dá para adicionar disco.
- COM instância paga, você pode anexar um disco persistente ao Web Service montado em `/var/data`, antes de cadastrar as fotos, além de criar backups dos arquivos.

Para testar o layout no celular sem enviar novas fotos, você pode começar SEM disco, sabendo dessa limitação.

## 5. Verificar publicação e testar no celular
Depois de criar o serviço, abra Logs. Espere o build do Docker e procure algo como `Started BackendApplication`.
Render fornecerá URL do tipo `https://chama-delivery-teste.onrender.com` (é EXEMPLO; confirme a URL verdadeira no painel do serviço).
Abra a URL HTTPS no celular por Wi-Fi ou 4G/5G. NÃO use `http://localhost:8081`, que só funciona no próprio computador.

**Banco novo começa vazio:** o HTML pode abrir, mas categorias/produtos/ADMIN antigo não serão copiados automaticamente. Para ter o catálogo completo no celular precisaremos criar dados de demonstração (sem informações de clientes reais). Nunca use senhas `123456` ou credenciais expostas para admin na internet.

## 6. Segurança, funcionamento e limitações
- Acesso pelo link `onrender.com` é PÚBLICO. Não há autenticação geral de homologação na frente do site.
- A V09.3 ainda NÃO está homologada para vendas reais. Não use o checkout publicamente antes de testar autenticação, autorização, pagamentos, concorrência, backups, idade e requisitos legais.
- A versão Render ativa o perfil `render` automaticamente no Dockerfile, e usa `server.port=${PORT:10000}`. `localhost:8081` continua separado, no IntelliJ, sem mexer nas suas credenciais locais.
- Se o Render encerrar a instância Free após 15 minutos de inatividade, a próxima visita pode demorar cerca de um minuto para abrir.

## Erros comuns
- **Port scan timeout / 502**: confirme Root Directory `backend`, Runtime Docker, perfil `render`, `PORT` e logs de inicialização.
- **Communications link failure / Access denied for user**: confira nome interno do serviço, região e credenciais MySQL, sem publicar os segredos.
- **Could not resolve placeholder JWT_SECRET**: falta a variável secreta no Render.
- **Build failed**: abra Build Logs; envie o TRECHO do erro, removendo segredos.
- **Site abre sem produtos**: banco MySQL novo está vazio; não é falha no deploy.

## Futuro domínio chamadelivery.com.br
Primeiro valide o serviço na URL Render. Depois registre o domínio se estiver disponível em https://registro.br/ e configure como domínio personalizado seguindo os DNS apresentados pelo Render. Não invente valores DNS.

Documentação Render:
- https://render.com/docs/docker
- https://render.com/docs/web-services
- https://render.com/docs/deploy-mysql
- https://render.com/docs/free
- https://render.com/docs/disks
