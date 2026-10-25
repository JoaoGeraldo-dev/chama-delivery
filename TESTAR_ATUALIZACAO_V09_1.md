# Chama Delivery — V09.1: central administrativa

Atualização criada sobre a V09. Não muda tabelas do MySQL, rotas Java ou checkout.

## Instalar

1. Faça backup da pasta `chama-delivery`.
2. Pare o Spring Boot no IntelliJ.
3. Se estiver usando **Somente arquivos alterados**, copie o conteúdo extraído de `chama-delivery` para dentro da pasta `chama-delivery` atual, mantendo `.git` e o `application.properties` local. Não apague o conteúdo da pasta antiga.
4. Inicie MySQL e Spring Boot, abra `http://localhost:8081/` e atualize com Ctrl+Shift+R.

## O que mudou

- Login pela loja com perfil `ADMIN` redireciona diretamente para `http://localhost:8081/admin.html`.
- `admin.html` agora é a central (blocos Pedidos, Produtos, Motoboys e Frete).
- `admin-pedidos.html` contém gestão de pedidos e pagamentos, inclusive cancelados.
- `admin-produtos.html` contém produtos, imagens, categorias e estoque.
- `admin-motoboys.html` contém cadastro e lista dos motoboys.
- `admin-frete.html` contém regiões e valores de entrega.
- O tema claro/escuro acompanha todas as páginas; a opção fica salva no navegador.
- Login ADMIN existente no navegador usa o mesmo token de sessão na central e nos módulos.

## Testar

1. Abra a loja e faça login como ADMIN (`admin@chama.com`, senha de teste configurada localmente).
2. Confirme o redirecionamento para `/admin.html` e a presença dos quatro blocos.
3. Entre em Pedidos. Confira se consegue visualizar os pedidos de teste e se o histórico de cancelados continua acessível.
4. Entre em Produtos. Confira se os produtos anteriores aparecem. Edite somente um produto fictício se quiser testar.
5. Entre em Motoboys. Confira se o cadastro existente aparece.
6. Entre em Frete. Confira se o bairro e a taxa que cadastrou anteriormente aparecem.
7. Teste os módulos em ambos os temas e em uma janela menor (celular).
8. Saia pela central e confira que os módulos pedem autenticação novamente.
9. Faça login como CLIENTE na loja: o cliente deve permanecer na loja, com o botão Pedidos normal.

## Limitações

- A central usa quatro consultas de API para mostrar indicadores. Se alguma não carregar, os módulos permanecem disponíveis.
- As páginas usam a lógica administrativa existente da V09. Teste no seu MySQL antes de considerar homologado.
- Sem alterações de esquema de banco nesta versão.
- SecurityConfig foi atualizado para servir as quatro páginas HTML novas sem exigir Bearer no carregamento inicial; as APIs permanecem restritas a ADMIN.
- Nunca publique `application.properties` com credenciais, tokens JWT ou credenciais de Pix.
