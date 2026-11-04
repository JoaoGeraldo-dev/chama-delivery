# CHAMA DELIVERY — V09.5 (NOVEMBRO/2026)

**Atualização acumulativa:** contém a V09.4 de segurança do ADMIN mais as novidades da V09.5. Foi criada a partir do pacote V09.4 preparado em 30/10, que por sua vez parte da V09.3 estável. **Não é código aprovado para produção.**

## O que entrou nesta entrega

1. **Estoque com ações claras:** `Editar`, `Desativar` / `Reativar` e `Excluir` (só produtos sem qualquer item de pedido). A verificação de exclusão acontece no servidor, com lock de banco. Produtos vendidos devem ser desativados: pedidos ficam intactos.
2. **Gerenciamento de administradores:** `Central ADMIN → Minha conta e segurança → Acessos administrativos`. Um ADMIN pode retirar a permissão de **outro** ADMIN; jamais da própria conta. A conta antiga passa a CLIENTE e as sessões anteriores são revogadas. Nenhum pedido é apagado.
3. **Fotos de perfil persistentes:** novos uploads de perfil são convertidos para PNG de 320×320 e salvos na tabela `fotos_perfil` do MySQL. Sobrevivem a redeploys do Render Free. Fotos antigas que só existiam no disco local não migram automaticamente: reenviar pelo perfil.
4. **Tentativas de login:** limite básico por e-mail, por instância, de 7 tentativas falhas em 15 minutos. Não substitui WAF nem rate limit distribuído de produção.
5. **Checkout controlado em homologação:** no Render, pedidos novos ficam **desativados por padrão**. Para testar o ciclo completo, configure `CHAMA_CHECKOUT_ENABLED=true` nas Environment Variables do Render, faça o deploy necessário e depois retorne a `false`. No IntelliJ local permanece habilitado por padrão.
6. **Sem falso catálogo online:** se a API não responder, o frontend online informa que o catálogo está indisponível. Não mostra produtos fictícios ou preços inventados. Modo demonstração apenas abrindo `index.html` diretamente por `file://`.
7. **Fotos de produto no Render Free:** upload local é recusado explicitamente quando não há disco persistente; siga usando a URL HTTPS da foto no Cloudinary. Em hospedagem com volume montado em `/var/data`, é possível configurar `chama.upload-disco-persistente=true` após verificar o volume.
8. **Mantidos da V09.4:** troca de senha, revogação de sessões JWT e recuperação por e-mail opcional (só com provedor Resend configurado).

## Como atualizar o projeto no Windows (SEM apagar dados)

1. Faça backup do diretório do projeto, e **exporte o MySQL local e online antes de um deploy com alterações de estrutura**. Proteja os arquivos SQL: têm dados pessoais.
2. Pare a execução Java no IntelliJ.
3. Extraia **`Chama_Delivery_V09_5_Atualizacao.zip`**, abra a pasta `chama-delivery` e copie seu conteúdo para a pasta `chama-delivery` que seu GitHub Desktop já usa. Substitua arquivos repetidos. Não copie uma pasta inteira `chama-delivery` por dentro da outra por engano.
4. Preserve o diretório oculto `.git`, o `backend/src/main/resources/application.properties` local e as variáveis de ambiente de Render/Aiven. Nunca faça commit desses arquivos privados.
5. Abra `backend` no IntelliJ como projeto Maven. Valide que Java 21 está selecionado e carregue as dependências Maven.
6. Execute local e acesse `http://localhost:8081/`. Faça os testes descritos em `TESTES_ANTES_DO_PUSH_V09_5.md`.
7. No GitHub Desktop → **Changes** confira todos os arquivos e ausência de segredos/SQL com clientes. Preencha Summary `feat: V09.5 estoque contas e fotos persistentes`, clique **Commit to main** e depois **Push origin** somente após passar nos testes locais.
8. No Render → serviço `chama-delivery-teste` → **Deploys** acompanhe a publicação automática (ou **Manual Deploy → Deploy latest commit** se auto-deploy estiver desativado). Não rode dois deploys ao mesmo tempo.
9. Confira login ADMIN, estoque, catálogo, fotos, além de `/pagamentos/configuracao` mostrar `checkoutHabilitado:false` no Render. **Não altere a URL da Aiven nem reimporte o banco todo.**

## Banco de dados

- Hibernate `ddl-auto=update` nos ambientes de testes deverá **criar apenas a tabela nova `fotos_perfil`** (e respeitar as colunas de segurança da V09.4). Isso **não substitui migrações Flyway/Liquibase em produção**.
- Confirme no Workbench: `SHOW TABLES FROM chama_delivery;` e `SELECT COUNT(*) FROM chama_delivery.fotos_perfil;`. No primeiro upload do perfil, deve surgir registro correspondente ao id do usuário.
- Excluir produto com pedidos retorna HTTP 409 e **não apaga histórico**.
- Revogar ADMIN não apaga o usuário: apenas altera `role` para `CLIENTE` e `sessao_versao` para UUID novo.

## Regras de hospedagem

- Render Free tem armazenamento efêmero. Fotos de perfil novas agora ficam no MySQL da Aiven, fotos de produtos ficam no Cloudinary (links HTTPS já cadastrados).
- Banco Free da Aiven pode suspender por inatividade e dificultar inicialização no Render; isso **não foi resolvido** pelo código.
- A V09.5 **não habilita Pix comercial**, reembolsos automáticos ou verificação de maioridade presencial. Não aceite pedidos reais.
- Recuperação ADMIN por Resend requer configurar as variáveis `CHAMA_RECUPERACAO_RESEND_API_KEY`, `CHAMA_RECUPERACAO_EMAIL_REMETENTE`, `CHAMA_RECUPERACAO_BASE_URL`; remetente/domínio precisam ser validados. Se não configurado, endpoint informa indisponível.

## Atenção ao checkout no Render

`application-render.properties` usa `chama.checkout.enabled=${CHAMA_CHECKOUT_ENABLED:false}`. A loja permanece visitável e permite visualizar produtos. O POST `/pedidos/checkout` recusa novos pedidos com HTTP 503 enquanto estiver `false`. Para um teste fechado, defina variável `CHAMA_CHECKOUT_ENABLED=true`, aguarde o deploy, teste com contas e endereços **fictícios**, e volte a `false`. Isso não autoriza vendas comerciais.

**Status de verificação desta entrega:** Java foi analisado sintaticamente, JavaScript passou no `node --check`; Maven e testes com MySQL real **não foram executados** neste ambiente, pois o Maven Wrapper não conseguiu baixar sua distribuição. Execute os testes no IntelliJ antes do Push.
