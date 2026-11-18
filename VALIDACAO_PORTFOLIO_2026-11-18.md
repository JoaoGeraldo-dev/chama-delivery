# Resultado da revisão técnica — 18/11/2026

**Fonte:** arquivo `chama-delivery.zip` fornecido nesta conversa. Este relatório **não** afirma que o projeto está pronto para operar comercialmente.

## Verificações realizadas

| Verificação | Resultado | Evidência/limite |
| --- | --- | --- |
| Integridade do ZIP | OK | Contém código-fonte Java, frontend, testes, Dockerfile, workflow e documentação |
| Relatórios JUnit presentes no ZIP | **117 aprovados / 0 falhas / 0 erros / 1 ignorado** | 26 relatórios `TEST-*.xml`; são resultados de execução **anterior** |
| Sintaxe JavaScript | **OK** | `node --check` passou nos 8 arquivos `.js` em `backend/src/main/resources/static/assets/` |
| Tentativa de empacotar com Maven Wrapper | **Não concluída** | A distribuição Maven não pôde ser baixada neste ambiente (`wget: Failed to fetch ...apache-maven-3.9.16-bin.zip`) |
| Teste integrado com banco MySQL descartável | **Pendente** | Sem banco e Maven acessíveis neste ambiente |
| Pix/Checkout Pro e webhooks via provedor real de teste | **Pendente** | Não houve homologação remota nesta revisão |
| Reembolso por API em sandbox | **Pendente** | A presença de código/testes simulados não substitui uma operação no provedor |
| Segurança do pacote | **Aplicada ao pacote de portfólio** | Removidos arquivos locais de segredos, `.git`, `.idea`, `target` e ambientes Postman |

## Atenção antes de publicar

O ZIP **original** inclui `backend/.chama-local-secrets.properties` com informações de configuração local e também o diretório `.git`. **Não publique o ZIP original**. O pacote preparado para portfólio exclui esses itens. O arquivo `application.properties` local também foi omitido; mantenha somente `application.properties.example` como referência.

Se alguma credencial do arquivo local tiver sido exposta em repositório público ou compartilhamento inseguro, **revogue-a e gere outra** no serviço correspondente. Um `.gitignore` não remove arquivos já rastreados nem limpa históricos anteriores.

## Como fechar a validação

1. No seu repositório Git local, abra uma branch de validação e copie os novos arquivos de documentação (não sobrescreva a pasta `.git`).
2. Faça push na branch e confirme o workflow `Validacao Chama Delivery (Java 21 + MySQL)` em **Actions**. Registre o link do run com todos os jobs verdes.
3. Em banco descartável, teste cadastro, login, papéis, estoque, pedido, entrega e cancelamento.
4. Configure staging HTTPS e **credenciais Mercado Pago de TESTE**; confirme Pix, notificações, estados do pedido e reembolso de ponta a ponta.
5. Use o projeto no portfólio como **MVP em homologação**, até que os cenários de produção estejam encerrados.

**Não habilitar cobranças reais nem usar banco de produção nesses testes.**
