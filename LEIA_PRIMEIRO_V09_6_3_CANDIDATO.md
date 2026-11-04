# Chama Delivery V09.6.3 — candidato à homologação (04/11/2026)

## O que foi corrigido nesta entrega

Partimos do ZIP completo V09.6.2, que o proprietário conseguiu iniciar localmente. Esta versão não altera a estrutura das tabelas, o Dockerfile nem a configuração do banco:

1. Compra no backend somente para role `CLIENTE` — proteção em duas camadas: Spring Security + `PedidoService.criarInterno`.
2. Com o checkout desligado (`CHAMA_CHECKOUT_ENABLED=false`), o sistema também impede **retomar** um link pendente do Mercado Pago. **Consultar** um pagamento existente continua possível para conciliar o status, assim como reembolsos administrativos autorizados.
3. Novo teste `CheckoutSegurancaTest` (cinco cenários) para papéis indevidos, loja pausada e MP suspenso.
4. Workflow `.github/workflows/validacao-chama-delivery.yml`: Java 21, MySQL 8.4 descartável, Maven unitário/contexto, teste de concorrência de estoque, sintaxe JavaScript e empacotamento. Nunca acessa Aiven nem conta Mercado Pago reais.
5. Script `scripts/testar-local-windows.ps1` para executar `mvnw.cmd clean test` com as configurações **locais**.

## O que foi testado REALMENTE aqui

- Os scripts JavaScript foram checados com `node --check`.
- **17 verificações isoladas Java 21** foram executadas com sucesso, compilando os arquivos originais `RegraIdade`, `EntregaTexto`, `TentativasLoginService` e `MercadoPagoWebhookValidator` com pequenos stubs para as classes Spring: idade, endereços, bloqueio de login e HMAC de webhook.
- A estrutura do pacote, arquivos modificados e ausência de credenciais verificadas.
- **Não** foi possível rodar `mvn test` completo aqui: sem Maven instalado e sem DNS/acesso ao Maven Central, o Maven Wrapper falhou no download. O novo teste `CheckoutSegurancaTest` ainda depende dessa validação por CI/IntelliJ.
- **Não** testamos Pix/cartão reais, webhook remoto, reembolso real, carga concorrente com o MySQL da loja nem implantação V09.6.3 no Render.

## Como testar SEM derrubar a loja online

1. Faça backup do projeto e do banco local.
2. Substitua os arquivos no projeto local. Preserve `.git` e `backend/src/main/resources/application.properties`.
3. No IntelliJ use Java 21, abra `backend/pom.xml` como projeto Maven e execute `mvnw.cmd -B -ntp clean test` (ou o script do diretório `scripts/`). Tenha o MySQL local disponível. **Não aponte os testes para a Aiven.**
4. Compile e execute `BackendApplication`. Verifique `http://localhost:8081` e `/pagamentos/configuracao`.
5. Faça testes funcionais com dados fictícios em uma base descartável (roteiro abaixo).
6. No GitHub Desktop crie uma nova branch chamada **`validacao-v0963`**, partindo de `main`. Faça commit dos arquivos modificados nesta branch e clique **Publish branch**. **Não faça commit na main agora**: Render costuma fazer auto-deploy de main.
7. No GitHub, aba **Actions → Validacao Chama Delivery (Java 21 + MySQL)**. Veja todos os passos verdes. Se ficar vermelho, baixe o relatório JUnit e corrija antes de publicar.
8. Depois do CI verde, faça Pull Request `validacao-v0963` → `main` e merge. O Render deve iniciar um deploy do novo commit. Mantenha `CHAMA_CHECKOUT_ENABLED=false` em produção até os testes da integração MP estarem homologados.
9. Confira status **Live**, logs e checkout de homologação. Não confunda `Live` com aprovação para uso comercial.

### Teste funcional manual mínimo

- [ ] Cadastro CLIENTE e login com o **e-mail e a senha da conta criada**.
- [ ] Cadastro de endereço em área de entrega, cotação e carrinho (frete calculado pelo servidor).
- [ ] Pedido com **DINHEIRO** e confirmação de recebimento na entrega; verificar troco.
- [ ] Pedido com **CARTAO_ENTREGA** e confirmação do entregador.
- [ ] Pedido cancelado pelo ADMIN: estoque devolvido **uma única vez**.
- [ ] Produto desativado some do catálogo; exclusão de produto com histórico de pedidos bloqueada.
- [ ] Conta ENTREGADOR vê só suas entregas e não pode confirmar pedido de outro motoboy.
- [ ] Maioridade: cliente menor de 18 anos não pode comprar álcool; motoboy exige documento na entrega. Verificar conformidade legal **além** desses controles.
- [ ] Contas ADMIN/ENTREGADOR recebem HTTP 403 ao tentar `POST /pedidos/checkout` e `POST /pedidos/checkout-mercadopago`.
- [ ] No Render, com `CHAMA_CHECKOUT_ENABLED=false`, nova compra e retomada de link MP são bloqueadas; consulta de pagamento existente permanece possível.
- [ ] Em sandbox Mercado Pago: preferência criada, cartão/Pix de teste, pagamento pendente/aprovado/rejeitado, webhook assinado, consulta manual, cancelamento e reembolso. **Sem ativar produção.**

## Bloqueadores de lançamento comercial — NÃO marcar como concluídos

1. **Mercado Pago:** usar **credenciais de TESTE e conta compradora de TESTE**, configurar HTTPS para notificações. Validar todo o ciclo pelo provedor e não apenas pela tela local. O Checkout Pro não aceita `localhost` para `back_urls` (teste remoto/staging). Consulte o guia `MERCADO_PAGO_V09_6_GUIA.md`.
2. **Reserva de estoque:** pedidos MP não pagos/abandonados ainda carecem de política automática de expiração e liberação com conciliação segura. Implementar e homologar antes de comercializar.
3. **Pagamentos especiais:** confirmar múltiplas transações para uma compra, cobranças duplicadas, chargebacks/disputas e conciliação financeira. O tratamento atual é parcial.
4. **Banco de dados:** evitar `spring.jpa.hibernate.ddl-auto=update` em produção sem migrações versionadas e backup restaurável.
5. **Infraestrutura:** Render Free desliga após inatividade e usa disco efêmero; Aiven Free pode suspender serviço. Para operar de verdade, usar disponibilidade contínua, backups testados e armazenamento de imagens permanente.
6. **Conformidade:** venda de álcool exige regras legais, tributárias, licenças locais, verificação de idade/identidade e políticas de entrega. A autodeclaração não basta como garantia.
7. Segurança operacional: HTTPS, segredos exclusivos por ambiente, senhas fortes, limite distribuído de tentativas, monitoramento de falhas, privacy policy, procedimentos de reembolso/suporte.

**Não colocar chave de Mercado Pago, senha da Aiven ou segredo JWT no GitHub, no ZIP nem em prints.**
