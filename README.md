# Clube Delivery — API

[![CI](https://github.com/FernandoErivan/delivery-club/actions/workflows/ci.yml/badge.svg)](https://github.com/FernandoErivan/delivery-club/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-orange)
![Spring Boot 4.1](https://img.shields.io/badge/Spring_Boot-4.1-6DB33F)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-Neon-336791)
![Flyway](https://img.shields.io/badge/Flyway-migrations-CC0200)
![Docker](https://img.shields.io/badge/Docker-Render-2496ED)

API REST de um **clube de promoções e cupons para uma empresa de entregas**: os clientes descobrem promoções de restaurantes parceiros, resgatam um cupom e o usam no pedido; a administração gerencia parceiros e promoções e acompanha os resultados em um painel de indicadores.

É um projeto **em produção**, dividido em dois repositórios: esta API e o [front-end](https://github.com/FernandoErivan/clube-delivery) (React).

**Neste README:**
[Demonstração](#demonstração) ·
[Capturas de tela](#capturas-de-tela) ·
[Funcionalidades](#funcionalidades) ·
[Arquitetura](#arquitetura) ·
[Modelo de dados](#modelo-de-dados) ·
[Regras de negócio](#regras-de-negócio) ·
[Endpoints](#endpoints) ·
[Decisões técnicas](#decisões-técnicas) ·
[Rodando localmente](#rodando-localmente) ·
[Testes](#testes) ·
[Deploy](#deploy) ·
[Limitações e próximos passos](#limitações-e-próximos-passos)

## Demonstração

| Recurso | Link |
|---|---|
| Documentação interativa (Swagger) | https://delivery-club.onrender.com/swagger-ui/index.html |
| API (URL base) | https://delivery-club.onrender.com |
| Health check | https://delivery-club.onrender.com/actuator/health |
| Front-end publicado (Vercel) | **https://clube-delivery.vercel.app** |
| Front-end (código) | https://github.com/FernandoErivan/clube-delivery |

> A API roda no plano gratuito do Render, que **hiberna após um período sem uso**. O primeiro acesso depois de um tempo parado pode levar cerca de um minuto para responder; depois disso funciona normalmente.

**Testando em poucos minutos pelo Swagger:**

1. Abra o Swagger e faça `POST /api/auth/register` com seus dados (o cadastro público cria sempre um usuário comum).
2. Copie o `accessToken` da resposta, clique em **Authorize** e cole **apenas o token**.
3. `GET /api/promotions` lista as promoções disponíveis agora. Escolha um `id`.
4. `POST /api/coupons/redeem/{promotionId}` gera o seu cupom (formato `XXXXX-XXXXX`).
5. `POST /api/coupons/{code}/use` simula o uso do cupom em um pedido; `GET /api/users/me/coupons` mostra o histórico.

As rotas de administração (`/api/admin/**` e a escrita em estabelecimentos) exigem uma conta de administrador, que não é pública.

## Capturas de tela

A API não tem interface própria (a documentação interativa está no Swagger, no link acima). As imagens abaixo mostram o [front-end](https://github.com/FernandoErivan/clube-delivery) consumindo esta API, com dados de demonstração.

<p align="center">
  <img src="docs/screenshots/home-desktop.png" alt="Página inicial: busca, categorias e promoções, alimentadas por GET /api/promotions" width="860">
</p>

<p align="center">
  <img src="docs/screenshots/home-mobile.png" alt="Página inicial no celular" width="260">
  &nbsp;&nbsp;
  <img src="docs/screenshots/filtro-categoria-mobile.png" alt="Filtro por categoria no celular" width="260">
</p>

<p align="center">
  <img src="docs/screenshots/promocao-desktop.png" alt="Detalhe de uma promoção, com o botão para resgatar o cupom" width="700">
  <br>
  <sub>Detalhe da promoção: o botão chama <code>POST /api/coupons/redeem/{promotionId}</code></sub>
</p>

<p align="center">
  <img src="docs/screenshots/meus-cupons-desktop.png" alt="Meus cupons: códigos, status e botão para usar o cupom" width="700">
  <br>
  <sub>Meus cupons: <code>GET /api/users/me/coupons</code> e <code>POST /api/coupons/{code}/use</code></sub>
</p>

<p align="center">
  <img src="docs/screenshots/admin-estabelecimentos-desktop.png" alt="Painel administrativo: lista de estabelecimentos com filtro por categoria" width="700">
  <br>
  <sub>Painel administrativo (perfil ADMIN)</sub>
</p>

## Funcionalidades

**Visitante (sem login)**
- Consultar estabelecimentos e as promoções disponíveis agora, com busca por texto, filtros por categoria e estabelecimento, ordenação e paginação.
- Cadastrar-se, entrar e **recuperar a senha por e-mail**.

**Usuário logado**
- **Resgatar** o cupom de uma promoção (um por pessoa em cada promoção) e **usá-lo** uma única vez.
- Ver o histórico de cupons, com filtro por status; editar nome e telefone; **trocar a senha** (sem sair do aparelho atual); encerrar a sessão (logout que revoga o token).

**Administrador**
- Gerenciar **estabelecimentos** (com categorias oficiais) e **promoções** (cadastrar, editar, pausar, reativar, encerrar, excluir).
- **Painel de indicadores:** usuários, estabelecimentos, promoções ativas, cupons resgatados e usados, taxa de conversão e ranking das promoções mais resgatadas.

## Arquitetura

```mermaid
flowchart LR
    U([Navegador]) --> F["Front-end<br/>React + TanStack Start<br/>Vercel"]
    F -->|"HTTPS + JWT"| A["API Spring Boot<br/>Docker no Render"]
    A -->|"JDBC + Flyway"| D[("PostgreSQL<br/>Neon")]
    A -->|"API HTTP"| M["Brevo<br/>e-mails de recuperação de senha"]
```

A API segue a organização em camadas do Spring: **controller → service → repository**, com `record`s como DTOs e uma classe central de tratamento de erros.

| Pacote (`com.clubedelivery`) | Responsabilidade |
|---|---|
| `controller` | Rotas HTTP e documentação do Swagger (`@Operation`, `@Tag`); só delegam para os services |
| `service` | Regras de negócio, transações e envio de e-mail |
| `repository` | Spring Data JPA, `Specification` para filtros e consultas atômicas (`UPDATE` condicional) |
| `model` | Entidades JPA e enums (`PromotionStatus`, `CouponStatus`, `Role`, `EstablishmentCategory`) |
| `dto` | Contratos de entrada e saída da API, com validações (Bean Validation) |
| `security` | JWT (assinatura, validação de revogação e de versão da senha) e regras de acesso por rota |
| `exception` | Exceções de negócio e `GlobalExceptionHandler` (respostas `ProblemDetail`) |
| `config` | CORS, Swagger, relógio injetável, paginação, e-mail e inicializadores (admin e dados de demonstração) |

## Modelo de dados

O schema é versionado com **Flyway** (`src/main/resources/db/migration`) e o Hibernate apenas **valida** o mapeamento (`ddl-auto=validate`). O diagrama mostra o resultado das 7 migrations; os comentários indicam as regras que o próprio banco garante.

```mermaid
erDiagram
    ESTABLISHMENTS ||--o{ PROMOTIONS : "tem"
    PROMOTIONS ||--o{ COUPONS : "gera"
    USERS ||--o{ COUPONS : "resgata"
    COUPONS ||--o| COUPON_USAGES : "é usado em"
    USERS ||--o{ PASSWORD_RESET_TOKENS : "solicita"

    ESTABLISHMENTS {
        bigint id PK
        varchar name "NOT NULL, até 120"
        varchar description "até 500"
        varchar category "NOT NULL, CHECK (V7, recriada na V8): 22 categorias oficiais"
        varchar image_url "até 500"
        timestamptz created_at
    }
    PROMOTIONS {
        bigint id PK
        bigint establishment_id FK
        varchar title "NOT NULL, até 120"
        varchar description "até 500"
        int discount_percent "CHECK entre 1 e 100"
        timestamptz starts_at
        timestamptz expires_at "CHECK maior que starts_at"
        int max_redemptions "nulo = ilimitado"
        int redeemed_count "CHECK nunca passa do máximo"
        varchar status "ACTIVE, PAUSED ou EXPIRED"
        timestamptz created_at
    }
    USERS {
        bigint id PK
        varchar name
        varchar email UK
        varchar phone
        varchar password_hash "BCrypt"
        varchar role "USER ou ADMIN"
        int password_version "V6: sobe a cada troca de senha"
        timestamptz created_at
    }
    COUPONS {
        bigint id PK
        varchar code UK "formato XXXXX-XXXXX"
        bigint user_id FK "UNIQUE com promotion_id"
        bigint promotion_id FK "UNIQUE com user_id"
        varchar status "AVAILABLE, USED ou EXPIRED"
        timestamptz created_at
    }
    COUPON_USAGES {
        bigint id PK
        bigint coupon_id FK "UNIQUE: um uso por cupom"
        timestamptz used_at
    }
    PASSWORD_RESET_TOKENS {
        bigint id PK
        bigint user_id FK "ON DELETE CASCADE"
        varchar token_hash UK "só o SHA-256 do token"
        timestamptz expires_at
        timestamptz used_at
        timestamptz created_at
    }
    REVOKED_TOKENS {
        varchar jti PK "identificador do JWT revogado"
        timestamptz expires_at
        timestamptz revoked_at
    }
```

| Migration | O que cria ou altera | Regras garantidas pelo banco |
|---|---|---|
| `V1__create_establishments` | Tabela `establishments` | Índice funcional em `lower(category)` para o filtro por categoria |
| `V2__create_users` | Tabela `users` | `email` único; `role` limitado a `USER` ou `ADMIN` |
| `V3__create_promotions` | Tabela `promotions` | Desconto de 1 a 100; término depois do início; máximo de resgates maior que zero; contador nunca acima do máximo; `status` limitado aos 3 valores; índices por estabelecimento e por `(status, expires_at)` |
| `V4__create_coupons` | Tabelas `coupons` e `coupon_usages` | `code` único; **`UNIQUE (user_id, promotion_id)`** (um cupom por pessoa e promoção); `coupon_usages.coupon_id` único (cupom usado uma só vez) |
| `V5__create_revoked_tokens` | Tabela `revoked_tokens` | Chave primária no `jti`; índice em `expires_at` para a limpeza |
| `V6__password_reset` | Coluna `users.password_version` e tabela `password_reset_tokens` | `token_hash` único; remoção em cascata ao excluir o usuário; índice por `(user_id, created_at)` |
| `V7__establishment_category_check` | Constraint `chk_establishments_category` | `category` só aceita uma das categorias oficiais (eram 23) |
| `V8__remove_tapioca_category` | Recria a constraint sem a categoria *Tapioca* | `category` só aceita uma das **22 categorias oficiais**; estabelecimentos que estavam em *Tapioca* passam para *Lanches* |

> A V7 **para com uma mensagem clara** se existir estabelecimento com categoria fora da lista, sem alterar nenhum dado. Antes de publicá-la em um banco que já tem dados, confira com `SELECT category, count(*) FROM establishments GROUP BY category ORDER BY category;`.
>
> **Nunca edite uma migration já aplicada:** o Flyway guarda o checksum de cada uma e a aplicação deixa de iniciar. Mudanças viram uma migration nova (`V8__...`).

## Regras de negócio

### Autenticação e sessão

- **Cadastro:** público, e o perfil é **sempre `USER`** (nunca vem do cliente). O e-mail é normalizado (sem espaços, minúsculo) e único (409 se já existir). A senha tem de 8 a 72 caracteres com pelo menos uma letra e um número, e é guardada com **BCrypt**.
- **Login:** devolve um **JWT assinado com HS256** (padrão de 120 minutos, configurável) com as claims `sub` (e-mail), `uid`, `roles`, `jti` e `pv`. Credenciais inválidas dão sempre a mesma resposta (401), e a senha é comparada mesmo quando o e-mail não existe, para o tempo de resposta não revelar quais contas existem.
- **Logout:** o JWT é stateless, então o `jti` do token entra em uma lista de **revogados** (`revoked_tokens`) e ele passa a ser recusado (401) na hora, mesmo antes de expirar. Cada login gera um token novo, então encerrar uma sessão não afeta as outras do mesmo usuário. Entradas já vencidas são removidas a cada logout.
- **Versão da senha (`pv`):** cada JWT carrega a versão da senha em que foi emitido. Ao redefinir a senha, `users.password_version` sobe e **todos os tokens antigos deixam de valer**.
- **Permissões:**

| Quem | Rotas |
|---|---|
| Público | `/api/auth/**` (exceto logout), `GET /api/establishments/**`, `GET /api/promotions/**`, Swagger e `/actuator/health` |
| Usuário logado | `/api/users/me/**`, `/api/coupons/**`, `POST /api/auth/logout` |
| `ADMIN` | `/api/admin/**` e escrita (`POST`, `PUT`, `DELETE`) em `/api/establishments/**` |

### Estabelecimentos e categorias

Um estabelecimento só pode ter uma das **22 categorias oficiais**, em 3 grupos:

| Grupo | Categorias |
|---|---|
| Refeições e pratos | Brasileira, Marmita, Saudável, Vegetariana/Vegana, Massas, Carnes, Frutos do Mar, Japonesa, Chinesa, Árabe, Italiana |
| Lanches rápidos | Lanches, Hambúrguer, Pizzaria, Pastel, Salgados, Hot Dog |
| Doces e cafés | Doces e Bolos, Açaí, Sorvetes, Padaria, Cafeteria |

- **Duas camadas de proteção:** o `EstablishmentService` recusa qualquer outra categoria (HTTP 400, com a lista das aceitas na mensagem) e a constraint `chk_establishments_category` (criada na V7 e recriada na V8) barra escritas que não passem pela API (SQL manual, scripts).
- O texto é aceito sem diferenciar maiúsculas de minúsculas e ignorando espaços nas pontas, mas os **acentos precisam estar certos**. O que fica gravado é sempre a grafia oficial (`"  pizzaria "` vira `Pizzaria`).
- A lista existe em três lugares que precisam ficar iguais: o enum `EstablishmentCategory` (Java), a constraint do banco (a migration mais recente que a recria, hoje a V8) e `src/lib/categories.ts` no front-end. Para incluir, renomear ou remover uma categoria: altere o enum, crie uma migration que recrie a constraint (`DROP CONSTRAINT` e `ADD CONSTRAINT`, movendo antes os dados existentes, no caso de renomear ou remover) e atualize o front. Os testes de integração falham se alguma categoria do enum não for aceita pela constraint.
- O filtro `?category=` aceita qualquer texto, sem diferenciar maiúsculas de minúsculas (devolve lista vazia se a categoria não existir).
- Um estabelecimento com promoções vinculadas **não pode ser excluído** (409).

### Promoções

- Desconto percentual de **1 a 100**; o término precisa ser posterior ao início; `maxRedemptions` vazio significa **ilimitado**. Datas em ISO-8601 (ex.: `2026-12-31T23:59:59Z`).
- Status gravado: `ACTIVE`, `PAUSED` ou `EXPIRED`. O status **efetivo é calculado**: uma promoção `ACTIVE` com prazo vencido é tratada como expirada.
- **Listagem pública:** só promoções disponíveis agora (ativas, dentro do período e com saldo de resgates).
- **Detalhe público:** promoções pausadas ou que ainda não começaram respondem 404; as expiradas continuam visíveis.
- O administrador vê todas, de qualquer status, e pode pausar, reativar ou encerrar com `PATCH .../status`, sem reenviar os outros campos.
- Não é possível reduzir o máximo de resgates para menos do que já foi resgatado.
- Uma promoção **com cupons resgatados não pode ser excluída** (409): a saída é pausá-la.

### Cupons

```mermaid
flowchart TD
    A(["POST /api/coupons/redeem/{promotionId}"]) --> B{"Existe, não está pausada<br/>e já começou?"}
    B -- não --> E1["404 Promoção não encontrada"]
    B -- sim --> C{"Ativa, dentro do prazo<br/>e com saldo?"}
    C -- não --> E2["422 Promoção indisponível"]
    C -- sim --> D{"Este usuário já<br/>resgatou a promoção?"}
    D -- sim --> E3["409 Você já resgatou esta promoção"]
    D -- não --> F["UPDATE atômico:<br/>redeemed_count + 1<br/>somente se ainda houver saldo"]
    F -- "0 linhas" --> E4["422 Promoção esgotada"]
    F -- "1 linha" --> G["INSERT do cupom<br/>(UNIQUE usuário + promoção)"]
    G -- "violou a UNIQUE" --> E5["409 e a transação inteira<br/>é desfeita, devolvendo o saldo"]
    G -- ok --> H(["201 Cupom gerado"])
```

- **Um cupom por usuário e promoção:** checado no serviço e **garantido pela `UNIQUE` do banco**. Um duplo clique ou duas requisições simultâneas resultam em apenas um cupom.
- **Sem estourar o limite:** o saldo é reservado por **uma única instrução `UPDATE` condicional** (status, período e saldo validados na própria instrução). Com requisições simultâneas, o contador nunca passa do máximo.
- **Código:** `XXXXX-XXXXX`, gerado com `SecureRandom` a partir de um alfabeto sem caracteres ambíguos (sem `I`, `O`, `0` e `1`), fácil de ler e de digitar.
- **Uso:** somente o **dono** usa o cupom, **uma única vez** (`UPDATE` atômico + `UNIQUE` em `coupon_usages`). O código de outro usuário responde 404, sem revelar que ele existe. Promoção pausada ou vencida bloqueia o uso. No sistema real, quem chamaria seria o serviço de pedidos; aqui a rota simula o pedido.
- O status `EXPIRED` do cupom é **calculado** a partir do prazo da promoção, e o histórico aceita filtro por status efetivo (`AVAILABLE`, `USED`, `EXPIRED`).

### Troca de senha (estando logado)

`PUT /api/users/me/password` com `{ "currentPassword": "...", "newPassword": "..." }`.

- A **senha atual** é conferida. Se estiver errada, ou se a nova for igual à atual, a resposta é **422 com o campo em `fields`** (`currentPassword` ou `newPassword`), para o front mostrar a mensagem no campo certo. Não é 401 de propósito: o front trata 401 como "sessão expirada" e deslogaria a pessoa.
- A nova senha segue as mesmas regras do cadastro (8 a 72 caracteres, com letra e número) e é guardada com BCrypt.
- Ao trocar, a **versão da senha sobe** e **todos os tokens emitidos antes deixam de valer**, inclusive o desta chamada. Por isso a resposta é um `AuthResponse` com um **token novo**: o aparelho que fez a troca continua logado, e os outros (por exemplo, um acesso indevido) são encerrados.
- Os **links de "esqueci minha senha" ainda ativos** são invalidados, como na redefinição por e-mail.
- A operação inteira acontece em uma transação: se algo falhar, nada muda.

### Recuperação de senha

1. `POST /api/auth/forgot-password` com o e-mail. A resposta é **sempre a mesma** (202), exista a conta ou não, para não revelar quais e-mails estão cadastrados. Se a conta existir, um link de uso único, **válido por 30 minutos**, é enviado por e-mail.
2. O link abre o front em `/redefinir-senha?token=...`, que chama `POST /api/auth/reset-password` com o token e a nova senha.

Medidas de segurança: o token tem **256 bits** aleatórios e **só o SHA-256 dele fica no banco**; o uso é atômico (um token vale uma vez, mesmo com requisições simultâneas); um novo pedido invalida os links anteriores; no máximo **3 pedidos por hora por conta**; o e-mail é enviado **em segundo plano e somente depois do commit**, então o link nunca chega antes de o token existir no banco e uma falha do provedor não derruba a requisição; e, ao redefinir a senha, **todas as sessões antigas são encerradas**.

**Envio de e-mail:** `MAIL_PROVIDER=log` (padrão) só registra o e-mail no log, útil em desenvolvimento. Em produção use `MAIL_PROVIDER=brevo` com `MAIL_API_KEY` e `MAIL_FROM_EMAIL` (remetente verificado no Brevo). O envio usa a **API HTTP** do Brevo, porque o plano gratuito do Render bloqueia SMTP.

### Painel administrativo

`GET /api/admin/dashboard?top=5` (o `top` aceita de 1 a 20) devolve:

- `totalUsers`: só usuários comuns (administradores não entram na conta);
- `totalEstablishments` e `activePromotions` (ativas e dentro do período, sem considerar o saldo);
- `couponsRedeemed` e `couponsUsed`;
- `conversionRatePercent`: cupons usados ÷ resgatados × 100, com uma casa decimal (0 quando ainda não há cupons);
- `topPromotions`: ranking das promoções mais resgatadas, com os resgates e os usos de cada uma.

### Erros e paginação

Os erros seguem o formato **`ProblemDetail`** (RFC 9457), sem nunca vazar detalhes internos:

| Status | Quando |
|---|---|
| 400 | Dados inválidos (com o campo `fields`), parâmetro de ordenação não permitido, categoria fora da lista |
| 401 | Token ausente, inválido, expirado ou revogado; credenciais inválidas |
| 403 | Acesso negado para o perfil |
| 404 | Recurso inexistente (ou que não deve ser revelado, como o cupom de outra pessoa) |
| 409 | Conflito: e-mail já cadastrado, cupom já resgatado, exclusão bloqueada por vínculos |
| 422 | Regra de negócio: promoção indisponível ou esgotada, cupom já usado ou expirado, senha atual incorreta (com o campo em `fields`) |
| 500 | Erro inesperado (mensagem genérica; o detalhe fica só no log) |

Exemplo de resposta de validação (resumido):

```json
{
  "status": 400,
  "title": "Bad Request",
  "detail": "Dados inválidos",
  "fields": { "password": "A senha deve conter ao menos uma letra e um número" }
}
```

As listagens são paginadas (`page`, `size`, `sort`; padrão de 20 itens e máximo de 200) e respondem com `content` e `page { size, number, totalElements, totalPages }`. A ordenação só aceita campos permitidos de cada recurso; qualquer outro devolve 400 listando os válidos.

## Endpoints

São 24 rotas de API, agrupadas como no Swagger.

| Grupo | Método | Rota | Acesso |
|---|---|---|---|
| **Auth** | POST | `/api/auth/register` | público |
| | POST | `/api/auth/login` | público |
| | POST | `/api/auth/logout` (revoga o token atual, 204) | usuário logado |
| | POST | `/api/auth/forgot-password` (202) | público |
| | POST | `/api/auth/reset-password` | público |
| **Users** | GET / PUT | `/api/users/me` | usuário logado |
| | PUT | `/api/users/me/password` (devolve um token novo) | usuário logado |
| **Establishments** | GET | `/api/establishments?category=&name=&page=0&size=20&sort=name` | público |
| | GET | `/api/establishments/{id}` | público |
| | POST / PUT / DELETE | `/api/establishments[/{id}]` | ADMIN |
| **Promotions** | GET | `/api/promotions?q=&category=&establishmentId=&page=0&size=20&sort=expiresAt` | público |
| | GET | `/api/promotions/{id}` | público |
| **Coupons** | POST | `/api/coupons/redeem/{promotionId}` (201) | usuário logado |
| | POST | `/api/coupons/{code}/use` | dono do cupom |
| | GET | `/api/users/me/coupons?status=&page=0&size=20` | usuário logado |
| **Admin** | GET | `/api/admin/dashboard?top=5` | ADMIN |
| | GET | `/api/admin/promotions?q=&establishmentId=&status=` | ADMIN |
| | GET | `/api/admin/promotions/{id}` | ADMIN |
| | POST / PUT / DELETE | `/api/admin/promotions[/{id}]` | ADMIN |
| | PATCH | `/api/admin/promotions/{id}/status` (pausar, reativar ou encerrar) | ADMIN |
| — | GET | `/actuator/health` | público |

Autenticação: `POST /api/auth/login` devolve um `accessToken` (JWT). Envie-o no header `Authorization: Bearer <token>`. No Swagger, clique em **Authorize** e cole apenas o token.

## Decisões técnicas

- **Concorrência resolvida no banco, não só no código.** O saldo de resgates e o uso do cupom são `UPDATE`s condicionais atômicos, e as regras "um cupom por pessoa" e "cupom usado uma vez" têm `UNIQUE` no banco. Os testes de integração disparam resgates simultâneos para provar que o limite nunca é ultrapassado.
- **Defesa em profundidade.** Regras importantes valem na API **e** no banco (`CHECK` e `UNIQUE`): se um bug ou um SQL manual tentar gravar algo inválido, o banco recusa.
- **Segredos nunca em claro.** Senhas com BCrypt; tokens de redefinição só como SHA-256; o corpo do e-mail (que contém o link) nunca é registrado no log e o endereço é mascarado nas mensagens de erro.
- **Sem enumeração de contas na recuperação de senha e no login.** A recuperação de senha responde sempre igual, o login compara a senha mesmo quando o e-mail não existe, e o cupom de outra pessoa responde 404 como se não existisse.
- **Sessões revogáveis mesmo com JWT.** A lista de `jti` revogados e a versão da senha (`pv`) permitem encerrar sessões no servidor, algo que o JWT puro não oferece.
- **Troca de senha sem derrubar a sessão atual.** Como a troca invalida todos os tokens, a API devolve um token novo na própria resposta; só os outros aparelhos são desconectados. Os erros de regra (senha atual incorreta) voltam como 422 com o campo em `fields`, nunca como 401.
- **Efeitos colaterais depois do commit.** O e-mail só sai quando a transação foi confirmada, e em segundo plano.
- **Tempo injetável.** Um `Clock` é injetado nos services, o que torna testáveis as regras de prazo (promoção vencida, link expirado) sem esperar.
- **Consultas enxutas.** `@EntityGraph` evita o problema N+1 nas listagens, o histórico de cupons busca as datas de uso de toda a página em uma consulta só, e o ordenamento é validado contra uma lista de campos permitidos.
- **Operação.** `ddl-auto=validate`, pool de conexões pequeno (o Neon suspende o compute e limita conexões), Flyway pela conexão direta do Neon e imagem Docker em dois estágios, com usuário sem privilégios e limites de memória pensados para o plano gratuito.

**Stack:** Java 21, Spring Boot 4.1.2, Spring Security (OAuth2 Resource Server com Nimbus), Spring Data JPA/Hibernate, Flyway, PostgreSQL, springdoc (Swagger), Lombok, Maven, Docker, JUnit 5, Mockito e Testcontainers.

## Rodando localmente

**Requisitos:** JDK 21 e um PostgreSQL. Para os testes de integração, o Docker em execução.

1. **Banco.** Duas opções:
   - Crie um projeto no [Neon](https://neon.tech) (sugestão: um **branch** separado, como `development`, para o desenvolvimento) e use a conexão no formato **JDBC**, não `postgresql://`; ou
   - Suba um PostgreSQL local com Docker, sem criar conta:
     ```bash
     docker run --name clube-db -e POSTGRES_PASSWORD=postgres -e POSTGRES_DB=clube_delivery \
       -p 5432:5432 -d postgres:17-alpine
     # DB_URL=jdbc:postgresql://localhost:5432/clube_delivery  DB_USER=postgres  DB_PASSWORD=postgres
     ```
2. Copie `.env.example` para `.env` e preencha (veja a tabela abaixo). O arquivo já está no `.gitignore`: **nunca o versione**.
3. Execute:
   ```bash
   ./mvnw spring-boot:run
   ```
   (No IntelliJ: rode `ClubeDeliveryApplication`; o `.env` é lido da raiz do projeto, então confira o *Working directory* da configuração de execução.)
4. Swagger local: http://localhost:8080/swagger-ui.html

As migrations rodam sozinhas na inicialização, o administrador inicial é criado com `ADMIN_EMAIL` e `ADMIN_PASSWORD` e, com `SEED_DEMO_DATA=true`, são criados 6 estabelecimentos e 8 promoções de demonstração (uma única vez, sem duplicar).

### Variáveis de ambiente

| Variável | Obrigatória | Padrão | Para que serve |
|---|---|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | sim | — | Conexão com o PostgreSQL (formato JDBC) |
| `DB_DIRECT_URL` | não | `DB_URL` | Conexão **direta** (sem `-pooler`) do Neon, usada pelo Flyway |
| `JWT_SECRET` | sim | — | Segredo de assinatura (HS256): mínimo de 32 caracteres, aleatório |
| `JWT_EXPIRATION_MINUTES` | não | `120` | Validade do token |
| `ADMIN_EMAIL` | não | `admin@clubedelivery.com` | E-mail do administrador inicial |
| `ADMIN_PASSWORD` | sim | — | Senha do administrador inicial (mínimo de 8 caracteres) |
| `CORS_ALLOWED_ORIGINS` | não | `localhost:8080`, `:5173` e `:3000` | Origens do front liberadas, separadas por vírgula |
| `FRONTEND_URL` | não | `http://localhost:8080` | URL pública do front (monta o link do e-mail), sem barra no final |
| `MAIL_PROVIDER` | não | `log` | `log` ou `brevo` |
| `MAIL_API_KEY`, `MAIL_FROM_EMAIL`, `MAIL_FROM_NAME` | com `brevo` | — | Credenciais e remetente (verificado no Brevo) |
| `PASSWORD_RESET_EXPIRATION_MINUTES` | não | `30` | Validade do link de redefinição |
| `SEED_DEMO_DATA` | não | `false` | Cria dados de demonstração |
| `DEMO_USER_EMAIL`, `DEMO_USER_PASSWORD` | não | `demo@clubedelivery.com`, vazio | O usuário de demonstração só é criado se a senha for definida |
| `PORT` | não | `8080` | Porta (o Render define sozinho) |

Exemplo rápido com `curl`:

```bash
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"admin@clubedelivery.com","password":"SUA_SENHA"}' | jq -r .accessToken)

curl -X POST http://localhost:8080/api/establishments \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"name":"Pizzaria Napoli","description":"Forno a lenha","category":"Pizzaria"}'
```

## Testes

```bash
./mvnw test
```

São **156 testes automatizados** (96 unitários e 60 de integração, contados nos métodos `@Test`):

- **Unitários** (JUnit 5 e Mockito, sem banco): regras dos services, geração e validação do JWT, revogação de token, versão da senha, envio de e-mail, dados de demonstração e a lista de categorias.
- **Integração** (Testcontainers): sobem um **PostgreSQL 17 real** em container, aplicam as migrations do Flyway e exercitam a API inteira com autenticação JWT: cadastro e login, permissões por perfil, CORS, catálogo e filtros, ciclo completo de promoções e cupons, logout, recuperação e troca de senha, categorias (incluindo a constraint do banco) e dashboard. Cobrem também a **concorrência**: resgates simultâneos nunca ultrapassam o limite, e duplo clique e uso duplo são barrados.

Os testes de integração exigem o **Docker em execução** e nunca usam o banco do Neon.

### Integração contínua

A cada push na `main` e a cada pull request, o **GitHub Actions** (`.github/workflows/ci.yml`) roda dois jobs em paralelo:

- **Testes:** `./mvnw verify` com Java 21, incluindo os testes de integração com Testcontainers (o Docker já vem nos servidores do GitHub). Se algo falhar, os relatórios do Surefire ficam disponíveis como artefato da execução por 7 dias.
- **Imagem Docker:** constrói o mesmo `Dockerfile` usado no Render, sem publicar nada, para garantir que o deploy não vai quebrar por causa da imagem.

## Deploy

- **API no Render**, como container Docker (plano gratuito), com health check em `/actuator/health` e as variáveis configuradas no painel.
- **Banco no Neon**, com dois branches: `production` (usado pelo Render) e `development` (usado no `.env` local). As migrations são aplicadas na inicialização.
- **Front-end na Vercel.** O navegador só permite chamadas das origens listadas em `CORS_ALLOWED_ORIGINS`, então ao publicar o front adicione a URL dele a essa variável no Render, sem barra no final.
- **Ordem de publicação:** quando uma mudança envolve os dois lados, publique o **back-end antes** do front.

## Limitações e próximos passos

Limitações conhecidas:

- O **uso do cupom é simulado** por uma rota da API; não existe um serviço de pedidos real.
- Não há limite de tentativas no login, no cadastro e na troca de senha (o limite existe apenas nos pedidos de redefinição de senha: 3 por hora por conta). Na troca de senha, isso significa que quem tiver um token válido pode testar senhas atuais sem restrição.
- O cadastro responde 409 quando o e-mail já existe, o que revela que aquela conta está cadastrada (a recuperação de senha e o login não revelam).
- Sem domínio próprio, a entrega dos e-mails de recuperação pode cair na caixa de spam.
- O plano gratuito do Render hiberna a API por inatividade (veja a nota na [Demonstração](#demonstração)).

Próximos passos:

- Domínio próprio, para melhorar a entrega dos e-mails.
- Opcional: endpoint para o front buscar a lista de categorias da API, em vez de manter uma cópia.

---

Feito por [Fernando Erivan](https://github.com/FernandoErivan). Front-end: [clube-delivery](https://github.com/FernandoErivan/clube-delivery).
