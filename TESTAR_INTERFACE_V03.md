# Chama Delivery — Interface 03 (identidade aprovada)

## O que mudou

- **Fundo preto sólido** (`#000`) sem degradês nas seções nem nos cards.
- **Logo original** da garrafa e das chamas no canto superior esquerdo, sem texto. A arte original com `@chama.delivery` aparece **somente no banner**.
- Componentes laranja/dourado, cards minimalistas e ilustrações simples de combos e entrega.
- Layout desktop com carrinho lateral e layout mobile com navegação inferior e carrinho em gaveta.
- Catálogo, busca, filtros, favoritos locais, quantidades, carrinho e simulação sem pagamento.
- Integração com catálogo, login e pedidos existentes permanece na interface servida pelo Spring Boot.

## Testar sem Java/MySQL: modo demonstração

1. Baixe e extraia `Chama_Delivery_Interface_03_Demo.zip`.
2. Entre em `chama-interface`.
3. Abra `index.html` no Chrome/Edge (dois cliques). Não é necessário instalar nada.
4. Confirme que tem mais de 18 anos.
5. Teste: pesquisar Heineken, filtrar **Cervejas**, favoritar, adicionar ao carrinho, alterar quantidade, clicar em **Simular pedido**.
6. Abra também no celular ou use **F12 → modo dispositivo** no Chrome para ver o layout responsivo.

Atenção: produtos, preços e estoque do modo demonstração são **fictícios**. As imagens dos produtos são ilustrações vetoriais locais (não fotos oficiais). Nenhuma venda é feita nesse modo. A verificação de maioridade do protótipo não é uma verificação legal suficiente para vendas reais.

## Testar com Spring Boot e banco local

1. Faça **backup da pasta do seu projeto** antes de substituir qualquer arquivo.
2. Copie **apenas** `backend/src/main/resources/static/` da Atualização 03 para a mesma pasta do seu projeto local. NÃO substitua seu `application.properties`, banco ou código Java sem conferir diferenças.
3. Inicie MySQL e o Spring Boot no IntelliJ como já fazia (porta `8081`).
4. Abra `http://localhost:8081/`.
5. Se `GET /produtos` estiver acessível, a interface mostra **Catálogo conectado ao backend**; caso contrário, mostrará **Modo demonstração**, sem mascarar que o backend não respondeu.
6. Faça login só com credenciais de TESTE; procure seus pedidos existentes. **Criar pedido local de teste** requer confirmação e, se autorizado, altera de verdade o estoque do banco local.

Importante: esta versão ainda **não** está pronta para receber pedidos comerciais. Faltam endereço, frete, checkout real, pagamentos, proteção da operação, testes de concorrência e verificação adequada de maioridade na entrega.

## Segurança e versionamento

- Nunca subir para o Git um `.env`, `application.properties` com senha ou chave JWT, ou token do Postman.
- Nunca publicar preços fictícios como ofertas reais.
- Caso o GitHub Desktop mostre arquivos alterados, revise-os antes do commit.
- Mensagem sugerida para commit: `feat(frontend): aplica identidade visual preta e dourada do Chama Delivery`.

## Nota de validação

A interface foi testada em execução de navegador automatizada (Chromium, DOM/CSS/JS isolados) para visual desktop e celular e para: busca, listagem, carrinho, simulação e abertura de gaveta mobile. `node --check` passou. A integração efetiva Spring Boot + MySQL **não foi verificada** nesta execução.
