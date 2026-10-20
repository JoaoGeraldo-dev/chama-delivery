# CHAMA DELIVERY — Atualização 04 consolidada

**Base:** ZIP `chama-delivery - Copia.zip` enviado pelo usuário. A cópia original foi preservada durante a montagem; não incluímos o histórico `.git`, a `.idea` ou artefatos de `target` no novo ZIP.

## O que está entregue no código

1. Interface cliente V03 aprovada: preto sólido, garrafa flamejante no cabeçalho sem texto, arte com @ somente no banner, cartões minimalistas, layout responsivo, busca, filtros, favoritos, carrinho e confirmação de maioridade. Ilustrações e preços do modo demo são **fictícios**.
2. Endpoints antigos preservados: produtos, categorias, cadastro/login, JWT, criação e listagem dos próprios pedidos.
3. `GET /pedidos/{id}`: cliente só vê seu pedido; ADMIN pode consultar pedido de terceiros.
4. `GET /admin/pedidos` e `PATCH /admin/pedidos/{id}/status`: listar e alterar status de pedidos, somente ADMIN. Regra de transição: PENDENTE → CONFIRMADO → EM_PREPARO → SAIU_PARA_ENTREGA → ENTREGUE. Cancelamento antes de ENTREGUE repõe estoque uma única vez.
5. `http://localhost:8081/admin.html`: primeiro painel visual do ADMIN, para login, listagem e acompanhamento dos pedidos. A página é pública para permitir login, **mas seus dados e comandos exigem JWT com ROLE_ADMIN no servidor**.
6. Tratamento de pedido vazio/produto/quantidade inválidos, consolidação de itens repetidos, travamento pessimista de estoque durante criação de pedido e reposição no cancelamento. Proteção contra leitura de perfil de outro cliente. DELETE de produtos/categorias restrito ao ADMIN.

## Importante: o que NÃO foi validado neste ambiente

- **Compilação Java e testes de integração com MySQL:** não executados. O Maven Wrapper tentou baixar o Maven, mas o download não foi possível aqui.
- Não é versão pronta para operar uma adega real. Checkout real, endereço, área/taxa de entrega, regras de pagamento e liberação de pedidos ainda precisam ser desenvolvidos e testados.
- Painel ADMIN implementado, **não validado conectado ao MySQL**.
- A interface cliente anterior foi testada por navegador na entrega V03; nesta atualização, as sintaxes JavaScript passaram nas verificações, mas o navegador automatizado da sessão atual bloqueou abertura de páginas locais, então **não foi possível repetir o teste visual**.

## Como instalar sem perder nada

1. Faça uma cópia de segurança da sua pasta atual `chama-delivery`, do seu banco MySQL `chama_delivery` e do `application.properties` local.
2. Extraia o ZIP da Atualização 04 em **uma pasta nova**, sem sobrescrever de imediato seu projeto atual.
3. No IntelliJ, abra a pasta `backend` da nova versão como projeto Maven.
4. O ZIP **não contém** `backend/src/main/resources/application.properties`, para não compartilhar sua senha do banco ou sua chave JWT. Copie esse arquivo do seu projeto antigo para `backend/src/main/resources/` na pasta nova. Deixe-o fora do Git. Existe `application.properties.example` como referência para configurar por variáveis de ambiente.
5. Verifique que o MySQL está rodando, com o banco `chama_delivery` e seus dados existentes. **Não apague o banco nem execute scripts que reiniciem suas tabelas.**
6. No IntelliJ, importe o Maven e execute `BackendApplication`. Confira no console que a API subiu na porta 8081. Se falhar, guarde o erro do console.
7. Abra `http://localhost:8081/`, depois `http://localhost:8081/admin.html` para testar o painel (conta ADMIN).
8. Faça login com um usuário CLIENTE, confira GET `/pedidos` e `GET /pedidos/2` (somente se este pedido ainda existir e pertencer a você). Faça login no painel como ADMIN e teste as transições em **pedido de teste**, nunca com operação comercial.
9. Antes de commit, confira Changes no GitHub Desktop e exclua qualquer token, senha ou arquivo `application.properties`.

### Como testar os controles de segurança (Postman)

- GET `/pedidos/{id}` com cliente que não é dono → esperado `404`.
- GET `/admin/pedidos` com token CLIENTE → esperado `403`.
- PATCH `/admin/pedidos/2/status` com token ADMIN e body `{"status":"CONFIRMADO"}` → apenas se o pedido 2 estiver PENDENTE. Caso contrário, `409` para transição inválida.
- Pedido vazio `{"itens":[]}` → `400`.
- Pedido com mais unidades que o estoque → `400`, sem alteração parcial de estoque.

## Avisos sobre atualizações anteriores

A Atualização 04 **já inclui** os arquivos da interface V03; não precisa sobrepor Atualização 01, 02 ou 03 manualmente. Os endpoints e os dados que você já tinha no MySQL não são apagados por este ZIP. Entretanto `spring.jpa.hibernate.ddl-auto=update` pode alterar esquema ao iniciar; faça backup e valide o banco antes.

## Próximos módulos antes da inauguração

- Endereço completo e área atendida; cálculo de frete; horário de funcionamento; motoboy próprio e atribuição de entregas.
- Checkout comercial com seleção de pagamento, conferência antifraude e confirmação segura de pagamentos/PIX; retirada do aviso de teste somente após homologação.
- Verificação efetiva de maioridade e identidade na entrega, procedimentos para venda legal de bebidas, termos/LGPD e política de privacidade.
- Testes automatizados Java, integrações reais com MySQL, testes de concorrência e cancelamento, falhas de rede, segurança, acessibilidade e homologação ponta a ponta.
- Inventário administrativo ampliado (fotos reais dos produtos, cadastro e edição simplificados), configuração de taxas, relatórios e métricas.
- Deploy HTTPS com domínio, backups automáticos, variáveis de ambiente, logs/monitoramento, política de acesso ADMIN e credenciais fortes.

## Revisão didática prometida

Quando a versão para inauguração estiver estabilizada, estudar em ordem: Java e orientação a objetos → camadas Controller/Service/Repository → JPA/MySQL/transações → autenticação JWT e autorização → DTOs/validação → concorrência de estoque → HTML/CSS/JS e API fetch → testes → deploy. Revisar cada arquivo implementado com exercícios, sem repetir código sem explicação.
