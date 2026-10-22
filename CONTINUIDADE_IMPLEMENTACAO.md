# Chama Delivery — Continuidade da implementação

## Origem
Este pacote deriva do backup `chama-delivery - Copia.zip` de 09/10/2026, anterior às alterações feitas localmente pelo usuário nas conversas de 14/10. Compare antes de substituir o projeto local. **Não sobrescreva o repositório mais recente sem conferir o diff.**

## Alterações nesta entrega
- Corrigida chave extra em `PedidoRepository.java`.
- Implementado `GET /pedidos` no `PedidoController`.
- Implementado `GET /pedidos/{id}`: cliente só consulta seus pedidos; ADMIN pode consultar todos; pedidos alheios retornam 404.
- Adicionada validação inicial de itens vazios/nulos, ID nulo e quantidade inválida na criação de pedido.
- Protegido `DELETE /produtos/**` e `DELETE /categorias/**` exigindo role ADMIN.
- Consulta de pedidos marcada como transação somente leitura.

## Verificação
Foi tentada a compilação pelo Maven Wrapper, mas este ambiente não conseguiu baixar o Maven 3.9.16 do Maven Central. **Compilação e testes automatizados não foram concluídos**. É necessário compilar/testar em ambiente com dependências e MySQL disponíveis.

## Próximas tarefas
- Testar GET /pedidos/2 com CLIENTE dono, outro CLIENTE e ADMIN.
- Adicionar endpoints administrativos para listar e alterar status de pedidos.
- Criar testes automatizados, impedir concorrência de estoque e fechar validações/autorização.
- Endereço, frete, catálogo web, carrinho, painel ADMIN e preparação para lançamento.

## Segurança antes de produção
Trocar segredos de desenvolvimento por variáveis de ambiente; revisar configuração de CORS, regras de negócio e dados de teste. Não publicar JWTs, credenciais ou o arquivo de configuração com segredo de desenvolvimento.

## Revisão para estudo
Ao concluir a versão funcional, revisar passo a passo: arquitetura MVC, Java, entidades JPA, Spring Data, DTOs, autenticação JWT, authorization/roles, transações, validações, MySQL, testes, API REST e frontend.


## V07 (2026-10-22)
Backend para motoboys próprios, atribuição e confirmação com conferência de maioridade; painel ADMIN com cancelados ocultos por padrão sem excluir do banco, visíveis por filtro histórico. Conferir TESTAR_ATUALIZACAO_07.md e testar com MySQL. Maven indisponível neste ambiente.
