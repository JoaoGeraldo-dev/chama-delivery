# Chama Delivery — Protocolo de desenvolvimento (2026-10-19)

## Visão do produto
- Adega 100% delivery, com entregador próprio inicialmente e opção futura de terceirização.
- Referência de usabilidade: Zé Delivery, sem copiar marcas ou layouts proprietários.
- Uso futuro em negócio real **e** apresentação em portfólio.
- Aprendizado do usuário ocorrerá em uma revisão estruturada depois da implementação.

## Ciclo de desenvolvimento
1. Abrir o projeto entregue, conferir quais classes já existem, identificar diferenças em relação ao repositório mais recente.
2. Definir um incremento pequeno e seus critérios de aceitação.
3. Implementar sem reescrever funcionalidades confirmadas.
4. Executar testes automatizados e manuais quando o ambiente permitir; reportar limitações sem chamar algo de "testado" se não foi.
5. Empacotar o código e entregar instruções exatas, inclusive riscos ao aplicar mudanças em repositório local.
6. Documentar decisões, pendências de segurança, migrações e assuntos da revisão para estudo.
7. Não declarar pronto para clientes reais sem auditoria, testes, backup e requisitos legais de venda/entrega de bebidas alcoólicas.

## Marco 01 — Feito antes deste pacote
- CRUD de categorias/produtos, estoque, cadastro/login, JWT e criação de pedidos.
- Listagem de pedidos do usuário e consulta protegida por ID no pacote Atualização 01 (compilação não validada no ambiente).

## Marco 02 — Interface inicial (este pacote)
- HTML/CSS/JS sem build adicional, embutidos em static/ do Spring Boot.
- Catálogo mobile-first, pesquisa, filtros, carrinho, confirmação +18 inicial.
- Sem backend: modo demonstração com dados fictícios/ilustrativos e simulação **sem venda ou banco**.
- Com backend: lê GET /produtos (agora público); login/cadastro; consulta de pedidos; envio de pedido **APENAS DE TESTE**, pois endereço/frete/pagamento não estão prontos.
- Proteção existente para criar/alterar/excluir produtos continua exclusiva do ADMIN.

## Marcos seguintes
1. Verificar integração com backend/MySQL real e proteger GET /usuarios/{id} contra acesso a perfis alheios.
2. Painel ADMIN: listagem de pedidos, confirmação e transições válidas de status.
3. Endereço do cliente, área atendida, horários e cálculo de frete.
4. Check-out real e regra de maioridade/identificação (incluindo conferência na entrega).
5. Controle de estoque concorrente, validações e testes automatizados de autorização.
6. Pagamento seguro, devolução de estoque, cancelamento, auditoria e notificações.
7. Deploy, HTTPS, domínio, dados de produção e backups.
8. Revisão guiada: Java, OO, Spring Boot, Security/JWT, REST, camadas, DTO, JPA, MySQL, transações, testes, HTML, CSS, JavaScript e arquitetura de software.

## Bloqueios conhecidos
- Sem Maven/download de dependências e MySQL neste ambiente: integração Java e compilação **não verificadas**.
- O ZIP não contém application.properties com senhas/segredos; manter arquivo local fora do Git.
- Não publicar credenciais de desenvolvimento; usar variáveis de ambiente e rotacionar segredos.
- Não liberar pedidos comerciais antes de implementar endereço/frete/pagamento e validação de maioridade.
