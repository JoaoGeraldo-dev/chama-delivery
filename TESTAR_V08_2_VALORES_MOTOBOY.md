# Chama Delivery V08.2 — valores e pagamentos no painel do motoboy

## O que mudou

A página `/motoboy.html` apresenta, para cada entrega atribuída:

- Subtotal dos produtos, frete e total do pedido.
- Forma e situação do pagamento.
- **Dinheiro pendente:** valor a receber, valor para o qual o cliente solicitou troco e troco a devolver.
- **Cartão pendente:** valor que deve ser cobrado na maquininha.
- **Pix confirmado (`PAGO`):** aviso explícito **NÃO COBRAR**.
- **Pix aguardando confirmação:** aviso para não cobrar na entrega e aguardar confirmação no sistema.
- **Pedidos antigos, sem pagamento registrado:** aviso para consultar o ADMIN antes de cobrar.

A tela utiliza os valores informados pela API (`subtotal`, `frete`, `total`, `trocoPara`, `formaPagamento`, `statusPagamento`). O troco exibido é calculado em centavos inteiros para evitar erros de arredondamento na interface. A API continua sendo a fonte oficial dos valores.

**Não foram modificados endpoints, banco MySQL, regras de confirmação de pagamento ou outros painéis.**

## Como instalar

1. Faça backup da pasta do projeto e confirme que está usando a V08.1.
2. Pare o Spring Boot no IntelliJ.
3. Extraia o ZIP `Chama_Delivery_V08_2_Somente_Arquivos.zip`.
4. Copie o conteúdo da pasta `chama-delivery` do ZIP para dentro da sua pasta `chama-delivery`, aceitando substituir somente os arquivos repetidos.
5. Preserve `.git`, `application.properties` e seus dados do MySQL.
6. Reinicie o Spring Boot e abra `http://localhost:8081/motoboy.html`.
7. Use `Ctrl + Shift + R` para evitar arquivos antigos no cache.

## Teste guiado

**Motoboy:** entre com o e-mail e a senha que você cadastrou para o entregador (não use o login ADMIN).

1. Abra um pedido em `SAIU_PARA_ENTREGA`, como o pedido de teste #10, se ainda estiver nessa situação.
2. Confira as linhas Produtos (subtotal), Frete e Total do pedido.
3. Se o pedido foi em **dinheiro**, confira Valor a receber e, se aplicável, o valor para troco.
4. Para **cartão na entrega**, o aviso deve mostrar a cobrança na maquininha.
5. Para **Pix pago**, o sistema deve mostrar **NÃO COBRAR**. Não faça Pix real apenas para testar esta interface.
6. Confira a mesma tela com os temas claro/escuro e, se possível, no celular.
7. Não marque pagamento recebido sem de fato ter confirmado o recebimento; para simulações, use somente dados de teste.

Exemplo de cálculo: produtos R$ 7,99 + frete R$ 5,00 = total R$ 12,99; troco solicitado para R$ 25,00 => devolver R$ 12,01.

## Verificações realizadas no pacote

- `node --check` do JavaScript: aprovado.
- Testes do navegador com respostas de API simuladas para DINHEIRO, CARTAO_ENTREGA, PIX pago, PIX aguardando, e pedidos antigos: aprovados.
- Renderização do modo escuro e modo claro no navegador automatizado: inspecionada.

**Ainda depende de teste no computador do usuário:** fluxo com o MySQL e pedidos reais de desenvolvimento. Esta mudança não confirma integração de pagamentos e não habilita vendas comerciais.
