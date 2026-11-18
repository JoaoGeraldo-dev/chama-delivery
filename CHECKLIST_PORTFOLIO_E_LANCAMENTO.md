# Checklist prático — portfólio vs. lançamento comercial

São dois objetivos diferentes. Para **mostrar o projeto no portfólio**, não é obrigatório ter domínio próprio, email comercial ou pagamentos reais.

## Publicação no portfólio (GitHub/LinkedIn)

- [x] Código do frontend e backend organizado em pastas.
- [x] Documentação inicial de funcionalidades, arquitetura e tecnologias.
- [x] Workflow GitHub Actions configurado no código.
- [x] Relatórios anteriores com 117 testes aprovados (1 ignorado).
- [x] Sintaxe atual dos 8 scripts JavaScript verificada.
- [x] Pacote de apresentação sem segredos locais nem artefatos de build.
- [ ] Confirmar **novo workflow verde** no GitHub após aplicar a documentação/versão atual.
- [ ] Executar fluxo manual com dados fictícios: cliente → pedido → ADMIN → entregador.
- [ ] Capturar telas reais: catálogo, carrinho, pedido, painel ADMIN, financeiro, entregas.
- [ ] Gravar vídeo curto de demonstração (60–120 s) e incluir link no README.
- [ ] Fazer push dos documentos para a branch desejada e revisar a visibilidade do repositório.

**Portfólio pode ser publicado antes da homologação de pagamentos.** Descreva o Mercado Pago como funcionalidade em teste.

## Lançamento comercial — não considerado concluído

- [ ] Testes Maven de integração e concorrência no MySQL descartável com CI verde.
- [ ] Checkout e Pix no Mercado Pago com credenciais de teste e webhook HTTPS autenticado.
- [ ] Casos de aprovado, pendente, rejeitado, duplicado, cancelado, expiração, disputa e reembolso.
- [ ] Confirmação de valores e atualização de pedido somente após consulta autenticada ao provedor.
- [ ] Schema versionado, migrações controladas e backup restaurado em teste.
- [ ] Infraestrutura estável, observabilidade, recuperação de falhas e armazenamento persistente.
- [ ] Segurança, LGPD/política de privacidade e revisão das obrigações legais e comerciais aplicáveis.
- [ ] Ambiente de produção separado do staging; credenciais, webhook e pagamentos de produção homologados.

**Domínio próprio:** não é requisito técnico para a demonstração nem necessariamente para hospedagem HTTPS, mas configuração de email/remetente e requisitos de operação podem depender de um domínio verificado.

Referência de pagamentos no próprio projeto: [MERCADO_PAGO_CHECKLIST_LANCAMENTO.md](MERCADO_PAGO_CHECKLIST_LANCAMENTO.md).
