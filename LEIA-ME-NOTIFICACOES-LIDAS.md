# CHAMA DELIVERY — correção do botão “Marcar como lida”

## Causa confirmada no código
- O backend `NotificacoesController.java` responde com HTTP **204 No Content** depois de salvar a leitura.
- O frontend `assets/app.js`, na função `jsonFetch`, exigia resposta JSON até para HTTP 204.
- Resultado: o servidor pode gravar `lida_em`, mas a interface mostra “Não foi possível marcar como lida”.

## Arquivos incluídos
1. `backend/src/main/resources/static/assets/app.js` — aceita HTTP 204 e 205 como sucesso (sem corpo), mas preserva tratamento de erro para 4xx/5xx e a exigência de JSON nas demais respostas.
2. `backend/src/main/resources/static/index.html` — incrementa a versão do script de `v=101` para `v=102`, para não usar JavaScript antigo em cache.

## Instalação (Windows, apenas projeto LOCAL)
1. Faça backup dos dois arquivos existentes do projeto.
2. Extraia este ZIP na pasta raiz `chama-delivery`, mantendo a estrutura de diretórios, e confirme a substituição somente destes dois arquivos.
3. Reinicie o Spring Boot normalmente, pelo script `scripts/iniciar-teste-local.ps1`.
4. Atualize `http://localhost:8081` com `Ctrl+F5` (ou `Ctrl+Shift+R`), entre como cliente e abra o sininho.
5. Clique em **Marcar como lida** em um aviso não lido. O contador deverá diminuir e o aviso exibir `✓ Lida` sem toast de erro. Teste também **Marcar todas como lidas** quando houver avisos não lidos.
6. Se continuar dando erro, abra DevTools > Network, clique no pedido PATCH, e confira o status HTTP (`204` esperado); não compartilhe token `Authorization`.

## Validações locais desta correção
- `node --check` do arquivo app.js: passou.
- Teste simulado da função `jsonFetch`: HTTP 204 e 205 passam sem erro; HTTP 200 JSON continua retornando dados; HTTP 401 e HTTP 200 sem JSON continuam gerando erro.
- Não foi possível executar o navegador ligado ao banco MySQL do seu Windows daqui; valide o fluxo visual localmente.

## Segurança
- O ZIP contém somente os dois arquivos estáticos e este guia: nenhum token, segredo, banco, arquivo `.env`, `.git` ou alteração no Mercado Pago.
- Acesso por cliente e validação JWT existentes permanecem inalterados.
- Faça commit/push apenas na sua branch `feature/financeiro-mercado-pago`, depois do teste local e de conferir os arquivos alterados no GitHub Desktop.
