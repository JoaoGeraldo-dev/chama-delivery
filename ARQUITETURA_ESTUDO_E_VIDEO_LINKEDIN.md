# Estudo do projeto e roteiro de vídeo — CHAMA DELIVERY

**Tema do vídeo:** construindo um MVP full-stack de delivery de bebidas com Java, Spring Boot, MySQL e deploy na nuvem. Apresente como **homologação/portfólio**, nunca como solução comercial 100% pronta.

## Diagrama geral (Mermaid — renderiza no GitHub)

```mermaid
flowchart TD
  C[Cliente: navegador desktop ou mobile] --> W[Interface HTML/CSS/JS]
  A[ADMIN] --> P[Painel administrativo]
  M[Entregador] --> D[Painel motoboy]
  W --> API[Spring Boot Java 21 - REST API]
  P --> API
  D --> API
  API --> S[Spring Security + JWT + BCrypt]
  API --> B[(MySQL - Aiven para testes)]
  W --> IMG[Cloudinary: imagens de produtos]
  API --> BLOB[(Tabela fotos_perfil)]
  BLOB -.-> B
  API --> PIX[Asaas Sandbox: integração de homologação]
```

## Roteiro de estudo por módulos

1. **Fundamentos Java:** classes, objetos, enums, records/DTOs, interfaces, tratamento de exceções, `BigDecimal` para preços e `LocalDate`.
2. **Spring Boot:** `@RestController`, `@Service`, injeção de dependência por construtor, mapeamento de rotas HTTP e resposta de APIs.
3. **JPA/MySQL:** `@Entity`, `@Repository` (Spring Data), relações Produto/Categoria e Pedido/Itens, transações `@Transactional`, `PESSIMISTIC_WRITE` para estoque.
4. **Autenticação:** cadastro com BCrypt, JWT assinado, papéis `CLIENTE`, `ADMIN`, `ENTREGADOR`, validação de papel no backend e invalidação de token quando muda senha/permissão.
5. **Frontend sem framework:** DOM, `fetch`, promises, sessionStorage para sessão, localStorage somente para carrinho/preferência visual, modais e sugestões da busca.
6. **Negócio:** carrinho, checkout com token de idempotência, cálculo de frete por bairro, pedidos, fluxo de estados, confirmação da entrega e estoque.
7. **Arquivos:** upload JPG/PNG validado, foto de produto via HTTPS Cloudinary e avatar 320×320 PNG persistido no MySQL.
8. **Deploy e DevOps:** Git → GitHub → Render (Docker), Aiven MySQL, variáveis de ambiente e HTTPS, logs e recuperação de uma versão estável.

## Onde encontrar cada parte do código

- `backend/src/main/java/com/chamadelivery/backend/controller/`: endpoints HTTP.
- `.../service/`: regras de negócio e validação.
- `.../repository/`: consultas, operações e locks do MySQL.
- `.../model/`: entidades JPA.
- `.../dto/`: dados transmitidos via API.
- `.../config/`: Spring Security/JWT e recursos de imagens.
- `backend/src/main/resources/static/`: páginas HTML e scripts do frontend.
- `backend/src/main/resources/application-render.properties`: parâmetros da hospedagem (valores secretos ficam no Render).
- `backend/src/test/`: testes unitários e de integração.

## Exemplo do fluxo de uma compra

```mermaid
sequenceDiagram
  participant C as Cliente
  participant API as Spring Boot
  participant DB as MySQL
  participant ADM as ADMIN
  participant M as Motoboy
  C->>API: POST /pedidos/checkout (JWT, endereço, itens, pagamento, token)
  API->>DB: Valida usuário, endereço e estoque (transação/lock)
  API->>DB: Salva pedido e desconta estoque
  API-->>C: ID, subtotal, frete, total, status
  ADM->>API: Confirma pedido, atribui motoboy
  M->>API: Confirma entrega
  API->>DB: Atualiza status do pedido
```

## Roteiro de vídeo sugerido (90 a 120 segundos)

**0–15s — O problema:** “Desenvolvi o Chama Delivery, um projeto full-stack de delivery de bebidas para praticar Java e transformar regras de negócio em um sistema funcional.”

**15–35s — Demonstração:** mostrar a home, pesquisa com sugestões, foto de produto, carrinho e frete por bairro; não expor dados reais ou senhas.

**35–60s — Três perfis:** mostrar cliente, painel ADMIN com estoque e pedidos, área do entregador. Explicar autorização de rotas no Spring Security.

**60–85s — Desafio técnico:** explicar como tratei compras simultâneas com transação e lock pessimista, idempotência no checkout e invalidação de JWT após mudanças de senha.

**85–110s — Nuvem e aprendizado:** mostrar GitHub, Render, Aiven e Cloudinary. Falar das dificuldades reais: falhas de deploy, banco gratuito suspenso e correções de segurança.

**110–120s — Próximos passos:** “É um MVP em homologação. Estou concluindo testes automatizados, pagamento Pix real, proteção de dados e requisitos legais antes de considerar uso comercial.”

## Perguntas que você deve saber responder

- Por que usar `BigDecimal` e não `double` para dinheiro?
- Qual a diferença entre `@Controller` e `@RestController`?
- Quem decide se o usuário é ADMIN: o frontend ou o backend?
- Como funciona a assinatura de JWT e por que uma sessão pode ser revogada mesmo antes de expirar?
- O que é `@Transactional` e por que o lock pessimista protege o estoque?
- Por que fotos salvas no disco do Render Free somem após um redeploy?
- Por que o Pix ainda está apenas em Sandbox e por que isso importa?

## Para postagem no LinkedIn: cuidados

Demonstre com contas fictícias; não revele nomes/e-mails reais, chaves JWT, tokens, credenciais, documentos, banco da Aiven ou conteúdo de pedidos pessoais. Valorize o raciocínio e os desafios, não apenas a interface. Não anuncie integração Pix comercial ou proteção legal completa antes de homologação.
