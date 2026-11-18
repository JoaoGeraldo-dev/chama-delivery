# CHAMA DELIVERY — Revisão de finalização local (08/11/2026)

## Entrega

Este é um **candidato à finalização local** com a implementação de combos/kit de bebidas. Não é uma homologação de produção nem uma garantia de que todos os fluxos estão validados no MySQL e Mercado Pago do desenvolvedor. O ambiente local do Windows e as credenciais não estão acessíveis daqui.

O projeto de base foi reconstruído a partir dos fontes e patches disponíveis na conversa, incluindo o Pix com modal premium e os testes corrigidos. **Confira alterações locais no GitHub Desktop antes de copiar**.

## Implementado nesta entrega

- Cadastro/edição de combos a partir do ADM em *Produtos e estoque*: categoria `Combos`, nome, foto, preço próprio, duas ou mais bebidas e quantidades por unidade do combo.
- Catálogo mostra o conteúdo de cada kit; `Ver combos` filtra os kits ativos em vez de mostrar aviso permanente.
- Estoque virtual calculado a partir da disponibilidade real de cada bebida componente; não há inventário separado de combo.
- Checkout de cartão, Pix ou dinheiro usa o preço cadastrado no servidor e agrega consumo de bebidas avulsas e componentes do combo.
- Venda de combo registra um **snapshot** de suas bebidas físicas. Cancelar devolve as unidades originais, mesmo se a receita do combo mudar depois.
- Um combo não pode incluir outro combo; combinações inválidas, itens repetidos, produtos inativos e quantidades abusivas são rejeitados pelo backend.
- Restrição de idade é propagada para combos contendo álcool.
- Não é possível aumentar estoque de combos virtuais nem registrar compra/custo financeiro direto de um combo; essas operações ficam reservadas às bebidas físicas.
- Exclusão de ingredientes usados em combos ou pedidos históricos é bloqueada.
- Novo `ComboServiceTest.java` com cinco testes de estoque, custo, idade, receita, checkout e cancelamento.

## O que foi testado neste ambiente

- `node --check` passou para `app.js` e `admin.js`.
- Simulação de navegador Chromium com APIs fictícias: editor do combo abriu, duas bebidas foram selecionadas, formulário enviou `comboItens=[{produtoId:1,quantidade:2},{produtoId:2,quantidade:1}]`, estoque virtual 0 no payload de cadastro e **nenhum erro JavaScript no navegador**.
- Verificação estática básica de arquivos e integridade dos ZIPs.

**Não foi possível compilar ou executar os testes Maven nesta sessão**, porque o Maven Wrapper tentou baixar a distribuição e a rede do contêiner bloqueou o download. O teste em navegador usa APIs fictícias: não comprova conexão ao banco. Os testes automatizados que você executou antes da implementação de combos não cobrem estas alterações.

## Instalação segura (sempre local)

1. Abra o GitHub Desktop na branch `feature/financeiro-mercado-pago`. Salve um commit/backup do estado atual. Não inclua o arquivo `.chama-local-secrets.properties`.
2. Pare o Spring Boot. Deixe o MySQL de teste funcionando. Antes de instalar, faça backup do schema `chama_delivery_teste` pelo MySQL Workbench, pois o JPA vai adicionar tabelas e a coluna `eh_combo`.
3. Extraia `CHAMA-DELIVERY-COMBOS-FINALIZACAO-LOCAL-PATCH.zip` na pasta principal `chama-delivery`, mantendo o caminho `backend/src/...` e substituindo **somente os arquivos incluídos**. Não substitua `.chama-local-secrets.properties` e não aplique o projeto completo por cima de mudanças locais não revisadas.
4. Abra um terminal PowerShell na pasta `backend` e rode:

   ```powershell
   .\mvnw.cmd "-Dtest=ComboServiceTest,ProdutoAdminTest,ProdutoExclusaoTest,CheckoutSegurancaTest" test
   .\mvnw.cmd test
   ```

   Ambos precisam terminar em `BUILD SUCCESS`. Se houver erro, **não faça commit do patch** nem use os combos em compras; envie o log.
5. Reinicie o Spring Boot com o script local já usado no projeto. Confira startup sem erros de migração JPA.
6. No ADM → **Produtos e estoque**, se necessário crie categoria `Combos`. Certifique-se de ter duas bebidas físicas ativas e em estoque (por exemplo, Coca-Cola e água). Selecione categoria Combos, componha o kit, defina preço e salve.
7. No site, abra **Ver combos** e confira ingredientes, preço, estoque e adição ao carrinho. Teste pedido com **dinheiro na entrega**, sem criar nova cobrança on-line.
8. Confira o estoque das bebidas antes e depois do pedido. Cancele esse pedido de teste e confirme que cada quantidade voltou exatamente ao valor anterior. Depois faça um pedido de outro combo e uma bebida avulsa igual a um componente para confirmar estoque compartilhado. Teste também tentar pedir mais kits que o estoque comporta (deve retornar erro sem descontar nada).
9. Teste no celular, menor de idade com combo alcoólico, edição de composição, desativação de ingrediente, e resgate do histórico. **Não faça Pix real**.

## Consultas seguras de auditoria (somente leitura)

```sql
SELECT id, nome, estoque, ativo FROM chama_delivery_teste.produtos ORDER BY id DESC;
SELECT c.combo_id, c.produto_id, p.nome, c.quantidade
  FROM chama_delivery_teste.combo_componentes c
  JOIN chama_delivery_teste.produtos p ON p.id = c.produto_id
 ORDER BY c.combo_id, c.produto_id;
SELECT p.id, p.status, p.status_pagamento, p.total
  FROM chama_delivery_teste.pedidos p ORDER BY p.id DESC LIMIT 10;
```

## Ainda pendente para um lançamento comercial

- Executar toda a suíte Maven e os testes de integração com **banco descartável**, sem rodar scripts que apagam o schema em uso. `EstoqueConcorrenteIT` contém `create-drop`: NÃO ativá-lo no banco atual com pedidos de teste.
- Confirmar a inserção das tabelas `combo_componentes` e `itens_pedido_componentes` e ciclo real de cadastro, venda e cancelamento no MySQL local.
- Homologar estorno/reembolso de pedidos **pagos** com Mercado Pago. Cancelar um pedido no site não prova estorno de dinheiro.
- Testar envio de e-mails em remetente autorizado no Resend; envio está desligado por padrão sem credenciais.
- Pix: QR Code e Copia e Cola estão funcionando no ambiente de teste, **não há confirmação de Pix realmente pago**; não transfira dinheiro real para homologar.
- Revisão de segurança, backup, restauração, cadastro de estoque real, frete, proteção de dados, cadastro de maiores de idade e ambiente de publicação antes de usar comercialmente.
- Rotacionar chaves privadas que já foram incluídas em arquivos compartilhados anteriormente, antes da publicação; nunca compartilhar credenciais ou projetos contendo `secrets`.

### Observação de compatibilidade

O patch se baseia nos arquivos do projeto e nas atualizações Pix/Webhook fornecidos nesta conversa. Se seu GitHub contém mudanças mais recentes que não foram anexadas aqui, reconcilie esses arquivos antes de sobrescrevê-los. Use o patch como base de testes, não como publicação automática.
