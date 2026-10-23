# Chama Delivery V07.5 — tema claro/escuro em todas as telas

Ajuste exclusivamente visual, baseado na V07.4. Mantém as regras de pedidos, estoque,
login e motoboys. **Não altera banco de dados nem application.properties.**

## Instalação
1. Faça backup da pasta `chama-delivery`.
2. Pare o Spring Boot no IntelliJ.
3. Extraia o ZIP de arquivos modificados e copie o conteúdo de `chama-delivery` por cima da sua pasta atual (preserve `.git` e suas configurações).
4. Inicie o Spring Boot; no Chrome pressione `Ctrl + Shift + R` em cada tela.

## Testes visuais (sem criar pedidos)
1. Loja: `http://localhost:8081/`, mude para modo claro no topo.
2. ADMIN: `http://localhost:8081/admin.html`, deve abrir no modo claro. Confira login, lista, formulários e cards; o interruptor também está no topo.
3. Motoboy: `http://localhost:8081/motoboy.html`, deve abrir no modo claro. Confira login, cartões de entrega e links.
4. Em uma das páginas, volte ao modo escuro e atualize as outras; todas devem acompanhar.
5. Verifique o comportamento em celular ou na janela estreita.

O banner da loja no modo claro permanece claro (V07.4); o escuro mantém o JPG original.
Os pedidos e as entregas não são alterados ao trocar o tema.
