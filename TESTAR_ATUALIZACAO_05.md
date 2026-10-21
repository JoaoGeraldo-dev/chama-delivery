# Chama Delivery — Atualização 05: endereços e frete (desenvolvimento)

> **ATENÇÃO:** esta atualização ainda não foi homologada com um banco MySQL real neste ambiente. Use somente a cópia LOCAL do projeto, faça backup do banco `chama_delivery` e NÃO use em produção.

## O que mudou

- **Cliente autenticado:** cadastra, lista, seleciona e exclui os próprios endereços.
- **ADMIN:** cadastra e edita os bairros atendidos, cidade, UF, taxa fixa e ativação da região. Nenhuma região/taxa é cadastrada automaticamente.
- **Cotação:** servidor compara bairro + cidade + UF, ignorando diferenças de acento, maiúsculas e espaços; bloqueia endereços fora da cobertura.
- **Pedido de teste com entrega:** acrescenta `subtotal`, `frete` e uma cópia textual do endereço, recalculando preço e frete no servidor. O pedido desconta estoque no banco LOCAL.
- **Histórico:** pedidos antigos continuam aparecendo; não são convertidos nem recebem endereço retroativamente.
- **Pagamentos:** NÃO IMPLEMENTADOS. O botão do checkout está explicitamente marcado como teste. **Não é um checkout comercial.**

## Instalação segura no Windows

1. **Pare** o Spring Boot no IntelliJ e feche o site no navegador.
2. **Inicie o WampServer/MySQL**, se estiver parado, e **faça um backup/exportação** do banco `chama_delivery` no phpMyAdmin (estrutura e dados).
3. **Copie a pasta inteira** `Documentos/GitHub/chama-delivery` para uma pasta com o sufixo `-backup`.
4. Extraia `Chama_Delivery_Atualizacao_05_Somente_Arquivos.zip`.
5. **Copie o conteúdo extraído** (pasta `backend` e este guia) para *dentro* da sua pasta `chama-delivery`, aceitando a substituição de arquivos existentes. **Não apague a pasta original** nem `.git`.
6. O ZIP **não contém** `application.properties`, `.git`, senhas, JWT ou dados do banco. **Não altere** seu `application.properties` local.
7. Abra o projeto no IntelliJ; aguarde o Maven; execute `BackendApplication`.
8. Se aparecer `Started BackendApplication`, abra `http://localhost:8081/admin.html` para configurar uma região de TESTE.
9. Depois abra `http://localhost:8081/`; use `Ctrl+Shift+R` para atualizar HTML/JS sem cache.

**Importante:** o projeto atual usa `spring.jpa.hibernate.ddl-auto=update` em desenvolvimento. A inicialização poderá criar `enderecos`, `zonas_entrega` e novas colunas em `pedidos`; por isso o backup do banco **antes de ligar a versão nova é essencial**.

## Teste guiado — primeiro o ADMIN

1. Entre em `http://localhost:8081/admin.html` com sua conta ADMIN de testes.
2. Role até **Bairros atendidos e frete**.
3. Cadastre uma região de teste, usando **os mesmos dados que você colocará no endereço do cliente**. Exemplo fictício: bairro `Centro`, cidade `Cidade Teste`, UF `MG`, taxa `5.00`, `Ativo` marcado.
4. Clique em **Adicionar bairro**. Ela deverá aparecer na lista.
5. Edite a taxa usando **Editar** e confirme que o novo valor aparece.
6. O sistema compara o texto completo de bairro + cidade + UF, não procura rua no mapa.

## Teste guiado — depois o CLIENTE

1. Em `http://localhost:8081/`, entre com seu CLIENTE de testes (ou cadastre um).
2. Adicione um produto disponível ao carrinho.
3. Abra o carrinho e clique em **Escolher endereço e calcular frete**.
4. Clique em **+ Adicionar um endereço** e preencha um endereço FICTÍCIO com o mesmo bairro, cidade e UF do ADMIN. Use um CEP no formato `00000-000` (8 dígitos), sem usar dados pessoais reais de terceiros.
5. Clique em **Salvar endereço**. O sistema deverá calcular o frete. O valor total exibido é `subtotal + frete`.
6. Clique em **Confirmar pedido de teste**, leia o aviso e aceite **uma única vez**.
7. Deverá aparecer `Pedido de teste #... criado`. No menu **Pedidos**, a compra mais recente deverá mostrar subtotal, frete e endereço.
8. No painel ADMIN, a mesma compra deverá aparecer com o endereço e o frete.
9. Teste a proteção: mude o endereço para um bairro que NÃO foi cadastrado, clique **↻ Recalcular frete**. O checkout deve permanecer **desativado**.

Exemplo de valores apenas para conferir a soma: Heineken 1 × R$ 7,99 + frete fictício R$ 5,00 = **R$ 12,99**. O preço real do seu banco pode ser diferente.

## Problemas comuns

- **Não aparece a página:** verifique Wamp/MySQL, a porta `8081` e `Started BackendApplication`.
- **Erro de conexão com MySQL:** inicie o WampServer e confira que o serviço MySQL está ativo.
- **Bairro não atendido:** o bairro, a cidade e a UF devem coincidir com uma zona **ativa**; conferir acento/capitalização não é necessário. Abra o painel ADMIN e configure a região.
- **401 Unauthorized:** faça login novamente no site ou no painel ADMIN.
- **403 Forbidden no ADMIN:** confirme que o usuário tem `role=ADMIN`.
- **Insufficient stock:** teste com um produto que tenha estoque; o pedido de teste desconta o estoque real do banco de desenvolvimento.
- **Erro ao iniciar:** mande o texto de erro do IntelliJ (sem senhas/chaves) antes de mexer nos arquivos Java.

## Endpoints adicionados

| Método | Rota | Autorização |
|---|---|---|
| GET | `/enderecos` | autenticado (só próprios) |
| POST | `/enderecos` | autenticado |
| PUT | `/enderecos/{id}` | autenticado (dono) |
| DELETE | `/enderecos/{id}` | autenticado (dono) |
| GET | `/entrega/zonas` | público (zonas ativas) |
| GET | `/entrega/cotacao?enderecoId=ID` | autenticado (dono do endereço) |
| GET | `/admin/entrega/zonas` | ADMIN |
| POST | `/admin/entrega/zonas` | ADMIN |
| PUT | `/admin/entrega/zonas/{id}` | ADMIN |
| POST | `/pedidos/checkout-teste` | autenticado (cálculo no servidor) |

O endpoint antigo `POST /pedidos` permanece funcionando **somente como fluxo legado de testes**, para compatibilidade com testes anteriores.

## Testes realizados na preparação do ZIP

- [x] Sintaxe dos arquivos JS usando `node --check`.
- [x] Conferência de IDs dos HTMLs usados nos JS (sem seletores ausentes ou IDs duplicados).
- [x] Quatro testes de normalização de bairro/cidade/UF executados com `javac` e `java`.
- [ ] **Compilação Maven completa** — impedida pelo download de Maven indisponível no ambiente de preparação.
- [ ] **Testes navegador automatizados** — Chromium local bloqueou navegação por uma política do ambiente de preparação.
- [ ] **Integração real Spring Boot + MySQL** — somente no seu PC.

## Ainda falta para inaugurar

- Checkout comercial com forma de pagamento (Pix/na entrega), comprovante e reconciliação.
- Cadastro de produtos e imagens reais pelo painel ADMIN.
- Gestão completa dos motoboys (atribuição e acompanhamento das entregas).
- Horários de funcionamento, disponibilidade, regras de cancelamento e taxa mínima.
- Regras legais da venda de bebidas alcoólicas, mecanismos robustos de verificação de maioridade e conferência na entrega.
- Revisão completa de segurança/LGPD, testes automatizados backend e frontend, migrações versionadas, backups, hospedagem e monitoramento.
- **Rastreamento de endereços/mapa e CEP real ainda não existem.** A cobertura é por bairro/cidade/UF configurados manualmente.

Próximo desenvolvimento sugerido: checkout com formas de pagamento de teste e fluxo de status/atribuição de motoboy; sem ativar cobrança real até homologação.
