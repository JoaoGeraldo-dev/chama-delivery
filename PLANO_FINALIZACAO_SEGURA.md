# O que falta até o Chama Delivery estar pronto para operar

## Funcionalidades já implementadas (sujeitas à validação ponta a ponta)

- Catálogo, buscas e fotos de produto por URL; gestão de categorias, estoque e exclusão segura.
- Cadastro/login/perfil e fotos persistentes (V09.5); papéis ADMIN e ENTREGADOR; troca de senha e revogação de permissões.
- Endereços, cotação de frete por bairro, carrinho, checkout idempotente, pedidos/status, motoboys e confirmação de entrega.
- Pagamento dinheiro ou cartão **na entrega**. Pix **Sandbox não homologado**.
- Deploy de homologação Render + Aiven + Cloudinary.

## BLOQUEADORES DE INAUGURAÇÃO (não concluídos nesta versão)

1. **Segurança:** avaliação independente de autenticação, autorização, rate limiting distribuído, logs sensíveis e retenção de dados; política de privacidade/LGPD; proteção de dados de clientes.
2. **Maioridade:** validação da legislação aplicável e verificação efetiva da idade no recebimento (não apenas data informada pelo cliente). Responsabilidades da operação e do entregador.
3. **Pagamentos:** Pix real e webhook seguro com homologação de erros, duplicidade, cancelamento, reembolsos e conciliação; testar meios de pagamento na entrega com procedimento real.
4. **Disponibilidade/infra:** Aiven Free pode ser suspenso; Render Free é efêmero para arquivos e tem limitações de recursos; contratar infraestrutura estável, backups restauráveis, monitoramento e alertas.
5. **Banco:** substituir `spring.jpa.hibernate.ddl-auto=update` por migrações SQL versionadas (Flyway/Liquibase), testadas em staging.
6. **Qualidade:** rodar testes Maven, teste de compra concorrente em MySQL descartável, teste de carga real e testes manuais no celular; revisar falhas de rede.
7. **Comercial:** domínio próprio, termos de uso, política de cancelamento, estoque e entrega de operação real, licenças necessárias e suporte.

## Próxima sequência recomendada

- **Agora:** validar V09.5 local; revogar ADMIN antigo; testar fotos de perfil, estoque e checkout; realizar backup na Aiven.
- **Depois:** somente com teste aprovado, publicar na homologação via GitHub e Render; manter `CHAMA_CHECKOUT_ENABLED=false` quando não estiver testando.
- **Em seguida:** robustez (migrações, backups, testes integrados), maioridade/documentação e homologação de pagamento Pix.
- **Só então:** ambiente de produção separado, domínio, TLS, monitoramento e lançamento controlado.

**Estimativa de percentual de conclusão não é objetiva.** O código cobre grande parte das telas e fluxos, mas a preparação para pedidos reais ainda tem riscos importantes.
