# Chama Delivery — notificações no site e por e-mail

Atualização feita em cópia da versão **Mercado Pago + Financeiro**, sem tocar em Aiven/Render.

## O que foi incluído

- Sininho **Avisos** no cabeçalho do site para clientes autenticados, com contador de avisos não lidos.
- API com JWT: `GET /notificacoes`, `GET /notificacoes/nao-lidas`, `PATCH /notificacoes/{id}/lida`, `PATCH /notificacoes/ler-todas`. A consulta e a escrita são limitadas ao cliente autenticado.
- Avisos persistidos em tabela própria `notificacoes_cliente` no MySQL, com unicidade por pedido e tipo para evitar duplicação.
- Consulta periódica **a cada 20 segundos enquanto o site está aberto**. Não há push em segundo plano no celular e não há necessidade de permissão do navegador.
- Em **Meus pedidos**, uma linha de acompanhamento das etapas operacionais.
- Avisos para confirmação de pagamento, pedido confirmado, em preparo, saída para entrega, entregue, cancelado e estorno completo.
- Envio de e-mail transacional opcional por **Resend**, com chave de idempotência por notificação e até três tentativas.

## Testar localmente, sem enviar e-mails

1. Faça backup da pasta atual. Extraia a atualização em uma pasta separada ou copie os arquivos para sua branch de desenvolvimento.
2. **Não execute comandos de publicação.** Verifique no terminal que está usando `DB_URL=jdbc:mysql://localhost:3306/chama_delivery_teste`.
3. Deixe `CHAMA_NOTIFICACOES_EMAIL_HABILITADO=false` (é o padrão), e preserve as variáveis `JWT_SECRET`, `DB_PASSWORD`, e credenciais de teste já configuradas no seu terminal.
4. Na pasta `backend`, execute `./mvnw.cmd clean test` (PowerShell do Windows).
5. Execute `./mvnw.cmd spring-boot:run` no mesmo terminal onde estão suas variáveis.
6. O Hibernate com `ddl-auto=update` adicionará a tabela `notificacoes_cliente` **somente no banco indicado pela `DB_URL`**. Não rode contra bancos antigos ou de produção sem backup.
7. Com uma conta CLIENTE, entre no site e abra **Avisos**. Use outra janela para entrar como ADMIN e avançar um pedido de teste por CONFIRMADO, EM_PREPARO e SAIU_PARA_ENTREGA (depois de atribuir motoboy). O cliente recebe as novas mensagens na página aberta em até 20 s.
8. Se o teste envolver Mercado Pago, a notificação de pagamento só é criada após confirmação autenticada da API. **O webhook automático continua precisando de homologação**; se não chegar, use a opção de consulta manual para diagnosticar.

## Ativar e-mails de verdade (depois de testar o site)

É preciso criar uma conta na Resend, gerar uma chave de API e configurar um remetente autorizado/verificado. A funcionalidade de e-mail não envia nada sem esses dados.

No PowerShell do Windows, com a aplicação **parada**, no mesmo terminal da execução:

```powershell
$env:CHAMA_NOTIFICACOES_RESEND_API_KEY = [System.Net.NetworkCredential]::new('', (Read-Host 'API key Resend' -AsSecureString)).Password
$env:CHAMA_NOTIFICACOES_EMAIL_REMETENTE = 'Chama Delivery <pedidos@SEU-DOMINIO-VERIFICADO.com.br>'
$env:CHAMA_NOTIFICACOES_EMAIL_HABILITADO = 'true'
.\mvnw.cmd spring-boot:run
```

Use um e-mail de teste sob seu controle durante a homologação. As variáveis não devem ser gravadas no GitHub. A recuperação de senha ADMIN tem credenciais/configurações separadas — não as substitua.

O envio de cada e-mail ocorre depois que o evento foi gravado no banco, via rotina agendada (até 30 s em condições normais). Falhas de e-mail **não cancelam pedidos nem desfazem pagamentos**; cada notificação tem até 3 tentativas. O estado de envio não é mostrado publicamente ao cliente.

## Cuidados

- O sininho depende de uma sessão de cliente válida. Se o site estiver fechado, os avisos continuam no banco e aparecerão no próximo login, mas não serão push.
- Não se deve prometer entrega imediata de e-mail; spam, domínios não verificados e falhas do provedor podem impedir a entrega.
- Contas clientes de teste devem usar e-mails controlados por você; nunca envie mensagens reais para endereços aleatórios.
- `ddl-auto=update` é apenas para testes locais. Planeje migrações controladas antes de lançar.
