# Chama Delivery V09.4 — Segurança ADMIN (sobre a V09.3 estável)

Esta versão volta a partir da V09.3 Render estável. **Não** é a antiga V09.4/V09.4.1.

## Primeiro: backup e teste local

1. Backup do repositório e dos bancos MySQL, principalmente o da Aiven.
2. Copie o ZIP `Somente_Arquivos` sobre o projeto, mantendo `.git`, arquivos locais de configuração e mídia.
3. Rode o backend no IntelliJ, com o WampServer ligado, e entre em `http://localhost:8081/admin.html`.
4. O item `Minha conta e segurança` leva a `/admin-conta.html`.
5. Entre com a conta ADMIN **local** e teste: senha atual errada; senha fraca; confirmação divergente; senha correta e forte.
6. Depois de salvar, a página deve voltar para login. Verifique que a senha nova entra e a senha antiga não entra.
7. Um token antigo salvo em outra aba/dispositivo deverá receber HTTP 401.
8. Teste se um CLIENTE não tem acesso a APIs ` /admin/**` e se um token de usuário despromovido por DB perde acesso após alteração.

**Não cole nenhuma senha nova em chats, prints, GitHub ou logs.**

## Banco (MySQL)

O perfil `render` da V09.3 já tem `spring.jpa.hibernate.ddl-auto=update`. A coluna
`sessao_versao` **já foi criada na Aiven como `VARCHAR(36)`** pela tentativa anterior da
V09.4, e a nova versão **preserva esse tipo**. Para uma instalação nova sem essa coluna,
ela será adicionada. Também serão adicionadas 3 colunas nullable:
`recuperacao_token_hash` VARCHAR(64), `recuperacao_expira_em` e
`recuperacao_solicitada_em`. Não reimporte o dump do MySQL local nem apague tabelas.

Novos tokens trazem `versaoSessao` (UUID em texto) e a marca `seguranca094`.
Os JWT da V09.3 e da tentativa antiga da V09.4 serão recusados:
todos os usuários precisarão entrar novamente após o deploy.
Tokens também são invalidados se a permissão (role) mudar no banco. A cada chamada autenticada há uma consulta adicional ao MySQL; acompanhe o banco e métricas.

## Recuperação por e-mail (opcional, não funciona sem configurar)

Foi criada tela `/recuperar-senha.html` para ADMIN, com token aleatório de uso único, SHA-256 no banco, validade de 20 min e intervalo de solicitação de 5 min por conta.
Para habilitar envio real, crie conta e remetente validado no provedor Resend e configure as variáveis **secretas somente no Render**:

- `CHAMA_RECUPERACAO_RESEND_API_KEY` (API Key)
- `CHAMA_RECUPERACAO_EMAIL_REMETENTE` (remetente autorizado, ex.: `Chama Delivery <acesso@seu-dominio-verificado>`)
- `CHAMA_RECUPERACAO_BASE_URL` (URL HTTPS pública real de testes, sem barra final)

A configuração Java abaixo usa essas variáveis como fallback de propriedade. **Sem elas**, a tentativa retorna 503; isso é intencional para não afirmar que um e-mail foi enviado.
Antes de divulgar recuperação, implementar limites por IP e monitoramento/alerta de abuso.

## Publicação no Render

- Não mexa no `backend/Dockerfile` nem em `application-render.properties`, que são da V09.3 estável.
- Faça commit no GitHub Desktop somente após teste no IntelliJ, e confirme a lista de arquivos.
- `Push origin`; acompanhe o serviço já existente `chama-delivery-teste` em Deploys.
- **Não** crie serviço, banco ou domínio novos; **não** altere o `SPRING_DATASOURCE_URL`.
- Após `Live`, abra a loja, refaça login, teste ADMIN, catálogo, fotos e pedidos *de demonstração*.
- A conta ADMIN antiga deve ser **despromovida com segurança** no banco online, após confirmar que a nova funciona; a nova proteção dos tokens corta suas permissões antigas, mas não desabilita a conta.

## Observação operacional

A aplicação Render Free e Aiven Free podem desligar por inatividade. Mantenha o banco Running ao validar deploy.
A versão anterior do app ainda é uma homologação, não pronta para compras reais, LGPD/idade, pagamentos e backups.

## Depois de confirmar o novo ADMIN: retirar permissão do ADMIN antigo

Não execute antes de confirmar que **a nova conta ADMIN consegue fazer login**. No Workbench conectado à Aiven, faça backup e depois verifique:

```sql
SELECT id, email, role FROM chama_delivery.usuarios WHERE role = 'ADMIN';
```

Se a antiga conta de teste ainda for `admin@chama.com` e ela **não é a nova conta**, você pode retirar sua permissão administrativa:

```sql
UPDATE chama_delivery.usuarios
SET role = 'CLIENTE', sessao_versao = UUID()
WHERE email = 'admin@chama.com' AND role = 'ADMIN';
```

Não exclua usuários com vínculos a pedidos. Depois faça novo `SELECT` e valide que a nova conta permanece como ADMIN. Em V09.4, tokens com permissão desatualizada não funcionam.
