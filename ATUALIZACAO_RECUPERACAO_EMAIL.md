# Atualização — recuperação de senha e notificações (19/11/2026)

## Instalação sem perder as credenciais

1. Pare backend, faça backup privado da pasta atual e confirme que a main está sincronizada.
2. No GitHub Desktop, crie uma branch `feature/recuperacao-senha-email` a partir da main.
3. Extraia a pasta `chama-delivery` deste ZIP sobre a pasta atual de mesmo nome. Se preferir, abra o ZIP e copie **o conteúdo** da pasta `chama-delivery` para dentro da pasta atual, confirmando a substituição dos arquivos. Não crie uma pasta `chama-delivery` dentro de outra. Não exclua o diretório original.
4. O ZIP não contém `.git`, `.chama-local-secrets.properties`, `.env` ou `target`. Seu arquivo privado e histórico local permanecem no lugar. Não publique o ZIP original com os segredos.
5. Adicione/ajuste as linhas abaixo no arquivo privado existente, sem duplicar chaves. Preserve seus tokens reais já configurados.

```properties
CHAMA_RECUPERACAO_RESEND_API_KEY=<chave nova já configurada>
CHAMA_RECUPERACAO_EMAIL_REMETENTE=onboarding@resend.dev
CHAMA_RECUPERACAO_BASE_URL=http://localhost:8081
CHAMA_RECUPERACAO_PERMITIR_HTTP_LOCAL=true
CHAMA_NOTIFICACOES_EMAIL_HABILITADO=true
CHAMA_NOTIFICACOES_RESEND_API_KEY=<chave nova já configurada>
CHAMA_NOTIFICACOES_EMAIL_REMETENTE=onboarding@resend.dev
CHAMA_NOTIFICACOES_EMAIL_INTERVALO_MS=30000
```

Não cole literalmente os placeholders da chave. Não mude o banco: use `chama_delivery_teste`. Não rode o configurador de novo se não for preciso. Não exponha o backend via túnel durante o teste de recuperação HTTP local. O link deve ser aberto no mesmo computador que executa o backend. Em deploy, use HTTPS e mantenha `CHAMA_RECUPERACAO_PERMITIR_HTTP_LOCAL=false`. Render e Railway ficam com essa opção desabilitada na configuração versionada.

## Testes manuais de recuperação

- Inicie WampServer e backend; em `http://localhost:8081`, faça login com a conta cliente cadastrada com o mesmo e-mail da conta Resend. Saia.
- Clique **Esqueci minha senha?**, informe o e-mail e solicite o link. A resposta é genérica para não revelar se há uma conta. Confira caixa de entrada, spam e o painel de logs do Resend; não compartilhe o link.
- Abra o link no mesmo PC. Defina uma senha exclusiva com ao menos 12 caracteres, letras e números, até 72 bytes UTF-8 (limite BCrypt). Teste o login com a nova senha, rejeição da senha anterior e rejeição ao reutilizar o link. Se houver uma sessão antiga, ela deve ser invalidada na próxima requisição autenticada.
- Repita com os perfis administrador e entregador quando houver uma caixa de e-mail de teste autorizada para cada um. Sem domínio verificado, apenas a caixa da conta Resend é permitida; não troque cargos de contas para forçar testes.
- Um novo pedido de recuperação é limitado a um a cada cinco minutos por conta durante o período de recuperação. O link expira em 20 minutos. O novo link usa o fragmento `#token=` (a página também aceita o formato antigo `?token=`).

## Testes manuais de notificações

- Com dados fictícios e checkout somente em homologação, crie um novo pedido com o cliente cujo e-mail coincide com o da conta Resend.
- Verifique e-mails de pagamento confirmado, pedido confirmado, em preparo, saiu para entrega, entregue, cancelado e estorno (use pedidos separados para entrega e cancelamento, conforme o fluxo). Aguarde o job de envio, que normalmente executa a cada 30 segundos.
- A tabela `notificacoes_cliente` pode ter nome diferente; confirme com `SHOW TABLES` antes de consultar. Verifique também o painel Resend. O job registra HTTP de recusa sem expor destinatário, token ou conteúdo.
- Não ative notificações com clientes reais no banco de testes. Os avisos internos continuam independentes do e-mail. Um envio aceito pelo Resend não comprova entrega na caixa postal.
- Sem domínio verificado, o remetente `onboarding@resend.dev` permite teste somente para o endereço da própria conta. Para clientes reais, configure domínio e remetente autorizados. Antes de divulgar, revogue credenciais antigas, audite o histórico e valide o fluxo de produção separadamente.

## Validação de código

Windows, dentro de `backend`:

```powershell
.\mvnw.cmd -Dtest=RecuperacaoSenhaServiceTest test
.\mvnw.cmd clean test
```

O GitHub Actions também roda o teste de concorrência MySQL `EstoqueConcorrenteIT`, JavaScript e empacotamento. Não publique credenciais; confira o diff antes de commitar. Sugestão: `feat: amplia recuperacao de senha e integra emails`.

- Os 8 JavaScripts passaram em `node --check` nesta atualização.
- Os testes Java foram acrescentados, mas **não executados**: o Maven Wrapper não conseguiu baixar a distribuição Maven 3.9.16 no ambiente de análise. O CI deve confirmar a compilação e a regressão.
- O envio real do Resend, o rollback em banco do envio falho e o comportamento das sessões em execução ainda precisam de teste funcional/de integração. Os testes unitários simulam o repositório e o provedor, não comprovam rollback no MySQL ou entrega de e-mail.
- Antes de produção, revisar limites de requisições por IP/globais, resistência a abuso (incluindo diferenças de tempo de resposta), entrega de e-mails, monitoramento, revogação de credenciais e demais requisitos de lançamento.
- Não houve alteração na lógica de Mercado Pago, controle de estoque, reembolsos, workflow do CI ou testes existentes. Não são necessárias migrações de schema para esta atualização.

Este guia substitui as orientações antigas que limitavam a recuperação à conta administrativa.
