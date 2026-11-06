# CHAMA DELIVERY — nova aba Financeiro (proposta de atualização)

Pacote desenvolvido sobre o ZIP fornecido em 04/11/2026. **Não foi publicado no Render nem aplicado ao seu Aiven.**

## O que foi feito
- Novo módulo `admin-financeiro.html` na Central Administrativa, com menu nos painéis existentes.
- Endpoint protegido por JWT/role ADMIN: `GET /admin/financeiro/resumo?mes=AAAA-MM`.
- Indicadores de valores efetivamente **pagos**: total recebido incluindo frete, venda de produtos, custo das mercadorias vendidas (CMV), compras registradas de estoque, lucro bruto *estimado*.
- Gráficos últimos 6 meses; lançamentos de compras (aumentam estoque com trava) e cadastro do custo médio do estoque inicial.
- Custo de cada item congelado no momento em que o pedido é criado; mudar preço de compra depois não reescreve pedidos antigos.
- API de registro: `POST /admin/financeiro/compras` com `produtoId`, `quantidade`, `custoUnitario`.
- API de custo inicial: `PUT /admin/financeiro/produtos/{id}/custo` com `custoUnitario`.
- Campo de custo do produto tem `@JsonIgnore`: não é exposto no catálogo público.

## Significado dos números
- **Total recebido** = total de pedidos com `statusPagamento=PAGO`, excluindo cancelados, no mês em que foram pagos (fallback para criação em registros antigos sem `pagamentoEm`).
- **Vendas de produtos** = subtotal de produtos, sem frete.
- **Compras para estoque** = pagamentos por mercadorias lançados na aba Financeiro naquele mês. Não são o CMV.
- **CMV** = custo médio unitário gravado em cada item de pedido novo multiplicado pela quantidade.
- **Lucro bruto estimado** = vendas de produtos - CMV. **Não é lucro líquido**, pois NÃO inclui taxas do gateway, entrega paga a motoboys, impostos, despesas operacionais e demais custos.
- O histórico de compras anteriores à implantação **não é inferido**. Pedidos pagos com itens sem custo histórico não exibem lucro bruto (aparece pendente), em vez de inventar valores.
- Pedidos antigos sem o status de pagamento `PAGO` confirmado não contam como recebidos.

## Instalação cuidadosa (local primeiro)
1. Faça backup do projeto atual e banco de dados Aiven, antes de alterar tabelas.
2. Descompacte este pacote numa pasta temporária. Copie/mescle os arquivos em `chama-delivery/backend/src/...` para os equivalentes do seu projeto. **Não sobrescreva seus arquivos de configuração.**
3. **Não inclua** tokens, `JWT_SECRET`, senhas Aiven ou `application.properties` reais nos commits.
4. No terminal do `backend`, execute `./mvnw test` (Linux/macOS) ou `mvnw.cmd test` (Windows). Pelo ZIP original o `mvnw` não tem permissão executável no Linux; use `sh mvnw test` se necessário.
5. Inicie o backend local. A migração automática `spring.jpa.hibernate.ddl-auto=update` existente criará as colunas `produtos.custo_unitario`, `itens_pedido.custo_unitario` e a tabela `compras_estoque` no banco apontado. **Confira qual banco está conectado antes de executar.** Em produção, prefira migração versionada e backup.
6. Entre em `/admin.html` com conta ADMIN e abra a nova aba "Financeiro"; valide leitura vazia.
7. No Financeiro, cadastre custo do estoque já existente. Registre **uma compra de teste apenas em banco de teste**, confirme que o estoque aumentou e o valor entrou no mês.
8. Execute um pedido, confirme pagamento na entrega com ADMIN e confira receita e custo no financeiro. Pedidos online dependem de homologação do Mercado Pago, ainda não alterada neste pacote.
9. Só depois de testes completos preparar commit/push/deploy.

## Limitações / pendências
- O Mercado Pago ainda utiliza o fluxo antigo de Preferences no código original; **este pacote NÃO adapta para Orders nem ativa pagamentos de produção**.
- Sem conexão de teste com banco real, sem compilação Maven online aqui. O JavaScript novo passou na checagem de sintaxe Node. Os testes JUnit foram escritos, mas precisam ser executados localmente.
- Ajustes antigos de estoque via "Produtos" não contam como compra financeira — lance compras novas em Financeiro.
