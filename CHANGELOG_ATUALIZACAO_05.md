# Atualização 05 — Endereço e frete

Base: `Chama_Delivery_Consolidado_04.zip` com correção `Chama_Delivery_Correcao_Pedido_04.zip` incorporada.

## Adicionado
- Entidades `Endereco`, `ZonaEntrega`; repositórios, DTOs, service e controllers REST.
- Cotação por zona e validação de propriedade do endereço.
- Campos `subtotal`, `frete`, `enderecoEntrega` em `Pedido` e resposta; antigos permanecem sem endereço.
- Checkout testável `POST /pedidos/checkout-teste`; não implementa pagamento.
- Modal de endereços/frete na interface e configuração das zonas no painel ADMIN.
- Confirmação de pedido de teste com endereço e frete, recalculados no servidor.
- Testes de normalização `EntregaTexto` feitos com JDK isolado.

## Mantido
- Paleta de preto sólido e laranja/dourado aprovada.
- Logo isolado no cabeçalho, logotipo com @ apenas no banner.
- Login e JWT, catálogo, filtros, carrinho, pedidos antigos, estoque, cancelamento, painel ADMIN existente.
- Arquivo `application.properties` local intocado.

## Limites
- Desacoplamento de vendas reais: nenhuma cobrança, pagamento ou entrega automática.
- Sem regiões ou valores pré-cadastrados. Administrador escolhe cobertura e taxas de desenvolvimento.
- Testes completos dependem do ambiente Windows com WampServer e Maven do usuário.
