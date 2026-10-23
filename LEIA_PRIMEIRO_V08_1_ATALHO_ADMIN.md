# Chama Delivery V08.1 — Atalho ADMIN na barra superior

Atualização visual e de navegação sobre a **V08**, sem alterações no banco e no backend.

## Alterações
- Ao entrar na loja com perfil `ADMIN`, o botão **Pedidos** no cabeçalho passa a ser **Painel ADMIN** e abre `/admin.html`.
- O botão equivalente no menu inferior do celular também muda para **Painel ADMIN**.
- Para `CLIENTE` ou visitante, o botão continua **Pedidos** e seu fluxo permanece inalterado.
- Removido o atalho ADMIN do rodapé, já que agora ele aparece no cabeçalho.
- Mantidos checkout, estoque, temas claro/escuro e área de motoboy.

## Instalação simples
1. Pare o Spring Boot.
2. Faça uma cópia da pasta do seu projeto.
3. Extraia o ZIP **Somente Arquivos**; copie os arquivos da pasta `chama-delivery` sobre os do seu projeto, respeitando os caminhos de cada arquivo.
4. Não apague `.git`, `application.properties` ou o banco MySQL.
5. Inicie o Spring Boot, abra `http://localhost:8081/` e pressione `Ctrl+Shift+R`.

## Teste
1. Faça login ADMIN na loja: `admin@chama.com`, senha de teste `123456`.
2. Verifique a opção **Painel ADMIN** onde antes estava **Pedidos** e clique. Esperado: `/admin.html`.
3. Saia da conta e entre como CLIENTE: `cliente.teste@chama.com`, senha de teste `123456`.
4. Verifique que o botão volta a ser **Pedidos**, e abre a lista de pedidos.
5. Opcional: repita em viewport mobile.

## Segurança
A troca de texto e destino é uma mudança de interface. As permissões ADMIN continuam sendo responsabilidade do Spring Security, no backend. Não confie apenas na exibição ou ocultação de botões.

## Estado de validação
Checagem de sintaxe JavaScript e testes de interface local realizados. O teste com login real/JWT e banco MySQL depende de validação no seu computador.
