> **Lançamento Mercado Pago (Checkout Pro via Orders):** siga [MERCADO_PAGO_CHECKLIST_LANCAMENTO.md](MERCADO_PAGO_CHECKLIST_LANCAMENTO.md). Não ativar pagamentos reais antes da homologação no staging e de um backup do banco Aiven.

# Chama Delivery — projeto completo

**Para testar localmente sem tocar no Aiven, comece por
`COMECE_AQUI_TESTE_LOCAL_CORRIGIDO.md`**.

No Windows, clique `CONFIGURAR-TESTE-LOCAL.cmd` uma unica vez para cadastrar
a senha LOCAL do MySQL e gerar automaticamente o segredo JWT. Depois execute
`INICIAR-TESTE-LOCAL.cmd` ou inicie pelo IntelliJ.

Esta versao inclui Financeiro no ADM e a migracao em andamento para Mercado Pago
Checkout Pro / Orders. O checkout permanece desativado ate a homologacao.
