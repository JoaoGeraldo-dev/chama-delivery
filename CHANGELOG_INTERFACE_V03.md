# Chama Delivery — Atualização 03

**Base:** Atualização 02 enviada anteriormente. Esta atualização altera somente os arquivos de interface em `backend/src/main/resources/static` e adiciona documentação. Não modifica regras de negócio Java, banco ou autenticação.

**Identidade aprovada:** preto sólido sem degradês; garrafa em chamas no header sem escrita; `@chama.delivery` apenas na arte do banner; detalhes laranja/dourado; cards promocionais minimalistas com traços de garrafas e entrega.

**Interface funcional:** catálogo vindo do backend quando acessível, fallback claramente identificado como demonstração, filtros, busca, carrinho e quantidade, favoritos salvos localmente, modal +18, login e histórico de pedidos quando backend está em execução. O checkout de demonstração não cria cobranças; com backend, existe apenas pedido LOCAL DE TESTE, que pede confirmação.

**Limites:** integração real precisa ser testada com MySQL no PC; imagens de itens são ilustrações; a página não suporta entrega comercial até haver checkout com endereço, frete e regras de maioridade/segurança suficientes.

**Próximas entregas recomendadas:** painel ADMIN (status do pedido), endereços e área de entrega, cálculo de frete, cancelamentos e reservas seguras de estoque, checkout/pagamento, testes finais, hospedagem, documentação para portfólio e curso/revisão completa das tecnologias.
