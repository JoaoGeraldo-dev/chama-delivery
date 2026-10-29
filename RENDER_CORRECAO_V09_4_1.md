# Chama Delivery V09.4.1 — tentativa de correcao de inicializacao no Render Free

## Diagnostico baseado nos logs enviados
- Deploy V09.4 (commit 572b4de) **falhou** com `Port scan timeout reached` apos cerca de 18 minutos.
- Aiven voltou a `Running`, e ao menos uma instancia iniciou `HikariPool`, `Tomcat` na porta 10000 e `BackendApplication`; contudo houve desligamento e o Render nao aprovou a V09.4.
- O perfil render ja tinha `server.address=0.0.0.0` e `server.port=${PORT:10000}`. Logo nao corrigimos uma porta que ja estava certa.
- **Causa definitiva nao confirmada** (podem existir limites da instancia Free, reinicios ou fatores na plataforma). Este pacote e um ajuste de recursos/inicializacao para testar, nao uma garantia.

## O que foi alterado
- `backend/Dockerfile`: heap maximo 240 MB, SerialGC, 1 processador ativo, JIT nivel 1 para inicio mais leve; Dockerfile continua iniciando a aplicacao via `java -jar`.
- `backend/src/main/resources/application-render.properties`: inicializacao lazy de beans para abrir a porta mais cedo; reducao de threads Tomcat; porta, banco, SSL e variaveis secretas preservados.
- Nenhuma tabela, dado MySQL ou imagem Cloudinary foi modificado.

## Publicar com seguranca
1. **Antes**, confirme que o MySQL da Aiven esta `Running` e que o Render ainda serve a ultima versao boa. Nao mude as credenciais.
2. Copie so os arquivos do zip de atualizacao para o seu repositorio local, sem substituir `.git` ou `application.properties`.
3. Execute/teste no IntelliJ com o perfil local normal. Faça backup do banco online antes de publicar.
4. GitHub Desktop -> Changes -> confira os 3 arquivos -> `Commit to main` com `fix: V09.4.1 inicializacao Render Free` -> `Push origin`.
5. No Render, observe o novo deploy de **novo commit**, sem acionar deploy manual repetidamente. Procure `Detected service running on port 10000` e `Your service is live`.
6. Se falhar, olhe **Runtime logs do deploy novo** e Events. Nao insista em reimplantar sem descobrir o motivo. A versao antiga continua como ultima implantacao bem-sucedida.
7. Quando aparecer Live, abra a loja e teste login ADMIN e troca de senha. O primeiro acesso pode ser mais lento por causa da inicializacao lazy.

**Nao indicado para operacao comercial**: ainda requer testes de carga, migracoes de schema, senhas fortes, hospedagem confiavel, backups e persistencia de fotos de perfil.
