# CHECKLIST DE HOMOLOGAÇÃO — Chama Delivery V09.5

Execute primeiro no `localhost:8081`, com MySQL local. Faça backup.

## Login e ADMIN

- [ ] Inicie o Spring Boot com Java 21 no IntelliJ; confirme que não há erro no console.
- [ ] Faça login com a conta ADMIN que você conhece (e-mail **e senha próprios**). Não utilize credenciais de teste fracas em sites públicos.
- [ ] Abra **Central ADMIN → Minha conta e segurança**; confira nome/e-mail.
- [ ] Liste administradores; sua própria conta deve indicar **Sua conta**, sem botão de revogação.
- [ ] Se houver duas contas ADMIN de TESTE, remova o acesso de uma conta antiga sem excluir o usuário. Confirme que ela não acessa mais `/admin/contas` com token antigo e que novos logins reconhecem o papel CLIENTE.
- [ ] Troque a senha da conta de teste usando a senha atual. O sistema deve pedir novo login; a senha antiga deve falhar.
- [ ] Faça sete tentativas erradas numa conta fictícia. Confirme bloqueio temporário. Não faça isso em conta importante.

## Produtos e histórico

- [ ] No ADMIN → Produtos, cadastre **produto fictício sem histórico**.
- [ ] Clique **Desativar**; o produto deve sumir do catálogo público. Clique **Reativar**; deve voltar.
- [ ] Clique **Excluir** e confirme; produto sem histórico deve ser removido da listagem.
- [ ] Num produto que já apareceu num pedido de teste, clique **Excluir**; deve aparecer mensagem de conflito. Desative-o; o pedido deve continuar no histórico.
- [ ] Confira que ajustes +/− de estoque continuam funcionando e respeitam estoque mínimo zero.

## Fotos de perfil

- [ ] Faça login como CLIENTE de teste, abra Perfil, envie PNG/JPG pequeno.
- [ ] Reinicie o Spring Boot; reabra perfil, foto deve permanecer (agora no MySQL).
- [ ] Faça logout e login com outro cliente; foto do primeiro não deve aparecer na conta do segundo.
- [ ] Exclua a foto do perfil; ela deve desaparecer também depois de reiniciar.

## Pedidos, entregas e pagamento

- [ ] Com checkout local habilitado, faça pedido fictício com dinheiro ou cartão na entrega.
- [ ] Confirme subtotal + frete + total no ADMIN e no painel do motoboy.
- [ ] Atribua motoboy, avance status, confirme entrega. Cancelamento de pedido de teste deve recompor estoque uma única vez.
- [ ] Dois checkouts do mesmo cliente com mesmo token não devem criar pedidos duplicados; testar em banco descartável.
- [ ] No Render com checkout bloqueado (`CHAMA_CHECKOUT_ENABLED=false`), botão do carrinho deve informar indisponibilidade, e `/pedidos/checkout` deve negar criação (HTTP 503).
- [ ] *Apenas durante testes autorizados:* alterar para `true`, repetir fluxo fictício e retornar a `false`.
- [ ] Fotos de produtos devem carregar de URLs HTTPS Cloudinary. No Render Free, upload local de produto deve ser recusado explicando o uso do Cloudinary.

## Infra e segurança

- [ ] Nenhuma senha, token, arquivo `.env`, `application.properties` privado, dump de banco ou foto pessoal é enviado ao GitHub.
- [ ] Salve backup antes do deploy. Verifique no Render `Live` **e** carregamento real do site depois.
- [ ] Na Aiven, cheque `Running` antes de concluir que uma falha de deploy é um problema do Java.
- [ ] Teste responsividade e contraste nos temas claro e escuro em celular.
- [ ] Confira a migração da tabela `fotos_perfil` na Aiven antes de habilitar envio de avatar.

## Automatizados no IntelliJ/Maven

No diretório `backend`:

```powershell
.\mvnw.cmd test
```

Para testar concorrência com MySQL **descartável**, existe `EstoqueConcorrenteIT`; nunca configure a URL para o banco real. O teste opt-in exige o schema exato `chama_delivery_teste` e uma variável de ambiente apropriada.

Se qualquer teste falhar, **não dê Push ao Render**. Envie as últimas linhas do console (oculte segredos) para investigação.
