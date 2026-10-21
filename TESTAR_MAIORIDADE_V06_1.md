# Chama Delivery V06.1 — Cadastro e confirmação de maioridade

## Alterações

- Removida a janela de +18 ao abrir a página inicial. A loja abre normalmente.
- Ao **Criar conta**, agora é necessário informar data de nascimento; o backend exige idade mínima de 18 anos.
- Contas antigas continuam fazendo login. Ao confirmar **novo** pedido de teste, serão solicitadas a informar a data de nascimento uma única vez.
- O backend impede pedidos sem data de nascimento válida, mesmo que alguém ignore a interface.
- **Atenção:** autodeclaração de nascimento não comprova identidade. Exigir verificação de documento na entrega.

## Como instalar

1. Faça backup do banco `chama_delivery` e do projeto local.
2. Pare o Spring Boot.
3. Copie o conteúdo da pasta `chama-delivery` deste ZIP por cima da sua pasta atual, escolhendo substituir arquivos repetidos. Não apague `.git` nem `backend/src/main/resources/application.properties`.
4. Inicie o MySQL e o Spring Boot. Caso use `spring.jpa.hibernate.ddl-auto=update`, será adicionada a coluna **nullable** `data_nascimento` à tabela de usuários; contas anteriores são preservadas. Para produção, planejar migração versionada.
5. Abra `http://localhost:8081/` e pressione Ctrl+Shift+R. Confira **V06.1** no rodapé.

## Teste A — navegação sem janela

O site deve abrir sem a antiga confirmação +18.

## Teste B — cadastro de novo cliente adulto

Em Entrar → Criar conta, a data de nascimento é obrigatória. Use dados fictícios no banco de desenvolvimento. O backend deve rejeitar menores de 18 anos.

## Teste C — cliente antigo

Login de desenvolvimento (somente se ainda estiver válido no seu banco): `cliente.teste@chama.com` / `123456`. Adicione produto, escolha endereço atendido, calcule frete e clique em Confirmar pedido de teste. Para um cliente sem data de nascimento registrada, aparece **Confirme sua idade**. Use uma data fictícia adulta, por exemplo `2000-01-01`. Depois é necessário confirmar o pedido explicitamente. Não clique repetidamente: cada pedido real de teste altera estoque.

## Teste D — segurança da API

`POST /pedidos/checkout-teste` não deve aceitar pedido de um usuário sem idade declarada ou com data inválida. Uma data futura ou menor de 18 anos deve ser rejeitada no `POST /usuarios/maioridade`.

## Observações

- A informação de data de nascimento fica no banco; evite usar dados pessoais reais em testes e não exponha DB dumps no GitHub.
- Os exemplos de senha são apenas para ambiente local.
- Esta é uma melhoria de controle, **não** uma solução definitiva de conformidade legal: conferir identidade e idade na entrega, além de avaliar requisitos de proteção de dados e de comércio de bebidas alcoólicas com profissionais competentes.
- Não compilei com as dependências Maven neste ambiente. Teste no IntelliJ antes de fazer commit.
