# Clube Delivery — API

<div align="center">

[Demo API](https://delivery-club.onrender.com/swagger-ui/index.html#/)

</div>

Clube de promoções para uma plataforma de entregas. Back-end em **Java 21 + Spring Boot**, banco **PostgreSQL (Neon)** e deploy no **Render**.

> Status: Fases 0 (infra), 1 (estabelecimentos), 2 (usuários + JWT), 3 (promoções), 4 (cupons) e 5 (dashboard admin) concluídas.
> Próxima etapa: testes de integração, CORS e documentação final.

## Rodando localmente

1. Crie um projeto no [Neon](https://neon.tech). Sugestão: use um **branch** separado (ex.: `dev`) para desenvolvimento.
2. Copie `.env.example` para `.env` e preencha com os dados do Neon (formato **JDBC**, não `postgresql://`), a senha do admin e o `JWT_SECRET`.
3. Execute:
   ```bash
   ./mvnw spring-boot:run
   ```
   (No IntelliJ: rode `ClubeDeliveryApplication`; o `.env` é lido da raiz do projeto — confira o *Working directory* da configuração de execução.)
4. Swagger: http://localhost:8080/swagger-ui.html

As migrations (`src/main/resources/db/migration`) rodam sozinhas na inicialização.

## Endpoints

| Método | Rota | Acesso |
|---|---|---|
| POST | `/api/auth/register` | público |
| POST | `/api/auth/login` | público |
| POST | `/api/auth/logout` (revoga o token atual) | usuário logado |
| POST | `/api/auth/forgot-password` (envia o link de redefinição por e-mail) | público |
| POST | `/api/auth/reset-password` (define a nova senha com o token do e-mail) | público |
| GET | `/api/users/me` | usuário logado |
| PUT | `/api/users/me` | usuário logado |
| GET | `/api/establishments?category=&name=&page=0&size=20&sort=name` | público |
| GET | `/api/establishments/{id}` | público |
| POST / PUT / DELETE | `/api/establishments[/{id}]` | ADMIN |
| GET | `/api/promotions?q=&category=&establishmentId=&page=0&size=20&sort=expiresAt` | público (só promoções disponíveis agora) |
| GET | `/api/promotions/{id}` | público |
| GET | `/api/admin/dashboard?top=5` (indicadores e ranking) | ADMIN |
| GET | `/api/admin/promotions?q=&establishmentId=&status=` | ADMIN |
| GET | `/api/admin/promotions/{id}` | ADMIN |
| POST / PUT / DELETE | `/api/admin/promotions[/{id}]` | ADMIN |
| PATCH | `/api/admin/promotions/{id}/status` (pausar/reativar/encerrar) | ADMIN |
| POST | `/api/coupons/redeem/{promotionId}` (resgata e gera o cupom) | usuário logado |
| GET | `/api/users/me/coupons?status=&page=0&size=20` (histórico) | usuário logado |
| POST | `/api/coupons/{code}/use` (simula o uso em um pedido) | dono do cupom |
| GET | `/actuator/health` | público |

Autenticação: `POST /api/auth/login` devolve um `accessToken` (JWT). Envie-o no header `Authorization: Bearer <token>`.
No Swagger: faça login, clique em **Authorize** e cole apenas o token.

**Logout:** como o JWT é stateless, `POST /api/auth/logout` guarda o identificador do token (`jti`) em uma lista de revogados e
ele passa a ser recusado (401) imediatamente, mesmo antes de expirar. As entradas já vencidas são removidas a cada logout.
Cada login gera um token novo, então encerrar uma sessão não afeta as outras do mesmo usuário.

## Recuperação de senha

1. `POST /api/auth/forgot-password` com o e-mail. A resposta é **sempre a mesma** (202), exista a conta ou não, para não revelar
   quais e-mails estão cadastrados. Se a conta existir, um link de uso único (válido por 30 minutos) é enviado por e-mail.
2. O link abre o front em `/redefinir-senha?token=...`. O front chama `POST /api/auth/reset-password` com o token e a nova senha.

Medidas de segurança: o token tem 256 bits aleatórios e **só o SHA-256 dele fica no banco**; o uso é atômico (um token só vale uma
vez, mesmo com requisições simultâneas); um novo pedido invalida os links anteriores; no máximo 3 pedidos por hora por conta;
o e-mail é enviado em segundo plano e somente após o commit; e, ao redefinir a senha, **todas as sessões antigas são
encerradas** (cada JWT carrega a versão da senha em que foi emitido).

**Envio de e-mail:** `MAIL_PROVIDER=log` (padrão) só registra o e-mail no log, útil em desenvolvimento. Em produção use
`MAIL_PROVIDER=brevo` com `MAIL_API_KEY` e `MAIL_FROM_EMAIL` (remetente verificado no Brevo). O envio usa a API HTTP do Brevo,
porque o plano gratuito do Render bloqueia SMTP. Defina também `FRONTEND_URL` com a URL pública do front (sem barra no final).

O administrador inicial é criado na primeira inicialização com `ADMIN_EMAIL` e `ADMIN_PASSWORD`.

Regras das promoções: desconto percentual de 1 a 100; término posterior ao início; `maxRedemptions` vazio = ilimitado.
Datas em ISO-8601 (ex.: `2026-12-31T23:59:59Z`). O status `EXPIRED` é calculado: uma promoção `ACTIVE` com prazo vencido é
tratada como expirada. Um estabelecimento com promoções vinculadas não pode ser excluído (409).

Regras dos cupons (todas validadas no servidor): um cupom por usuário e promoção (também garantido por `UNIQUE` no banco);
resgate só em promoções ativas, no período e com saldo (o contador é atualizado de forma atômica, sem estourar o limite mesmo
com requisições simultâneas); cupom usado uma única vez e somente pelo dono; promoção pausada ou vencida bloqueia o uso.
O status `EXPIRED` do cupom é calculado a partir do prazo da promoção. Promoções com cupons resgatados não podem ser excluídas (pause-as).

## Categorias de estabelecimento

Um estabelecimento só pode ter uma das **23 categorias oficiais**, organizadas em 3 grupos:

| Grupo | Categorias |
|---|---|
| Refeições e pratos | Brasileira, Marmita, Saudável, Vegetariana/Vegana, Massas, Carnes, Frutos do Mar, Japonesa, Chinesa, Árabe, Italiana |
| Lanches rápidos | Lanches, Hambúrguer, Pizzaria, Pastel, Salgados, Hot Dog, Tapioca |
| Doces e cafés | Doces e Bolos, Açaí, Sorvetes, Padaria, Cafeteria |

- **Duas camadas de proteção:** o `EstablishmentService` recusa qualquer outra categoria (HTTP 400, com a lista das aceitas na mensagem)
  e a constraint `chk_establishments_category` (migration V7) barra escritas que não passem pela API (SQL manual, scripts).
- O texto é aceito sem diferenciar maiúsculas de minúsculas e ignorando espaços nas pontas, mas os **acentos precisam estar certos**.
  O que fica gravado é sempre a grafia oficial (`"  pizzaria "` vira `Pizzaria`).
- A lista existe em três lugares que precisam ficar iguais: o enum `EstablishmentCategory` (Java), a migration V7 e `src/lib/categories.ts`
  no front-end. Para incluir uma categoria: adicione no enum, crie uma migration que recrie a constraint (`DROP CONSTRAINT` e
  `ADD CONSTRAINT`) e atualize o front. Os testes de integração falham se alguma categoria do enum não for aceita pela constraint.
- O filtro `?category=` continua aceitando qualquer texto (devolve lista vazia se a categoria não existir).

Exemplo:
```bash
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"admin@clubedelivery.com","password":"SUA_SENHA"}' | jq -r .accessToken)

curl -X POST http://localhost:8080/api/establishments \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"name":"Pizzaria Napoli","description":"Forno a lenha","category":"Pizzaria"}'
```

## Banco de dados

O schema é versionado com Flyway (`src/main/resources/db/migration`). As migrations rodam sozinhas na inicialização e o Hibernate
apenas **valida** o schema (`ddl-auto=validate`).

| Migration | O que cria ou altera |
|---|---|
| `V1__create_establishments` | Tabela `establishments` |
| `V2__create_users` | Tabela `users` |
| `V3__create_promotions` | Tabela `promotions` |
| `V4__create_coupons` | Tabelas `coupons` e `coupon_usages` |
| `V5__create_revoked_tokens` | Tabela `revoked_tokens` (logout com revogação de JWT) |
| `V6__password_reset` | Coluna `users.password_version` e tabela `password_reset_tokens` |
| `V7__establishment_category_check` | Constraint `chk_establishments_category` (categorias oficiais) |

> A V7 **para com uma mensagem clara** se existir estabelecimento com categoria fora da lista, sem alterar nenhum dado. Antes de
> publicá-la em um banco que já tem dados, confira com:
> `SELECT category, count(*) FROM establishments GROUP BY category ORDER BY category;`

## Front-end e CORS

O front-end (React/TanStack, gerado no Lovable) fica em outro repositório e consome esta API. O navegador só permite as chamadas
das origens listadas em `CORS_ALLOWED_ORIGINS` (padrão local: `http://localhost:8080`, `:5173` e `:3000`).
Ao publicar o front, adicione a URL dele a essa variável no Render, sem barra no final.

## Testes

```bash
./mvnw test
```

- **Unitários** (JUnit + Mockito): regras dos services, sem banco.
- **Integração** (Testcontainers): sobem um PostgreSQL real em container, aplicam as migrations do Flyway e exercitam a API
  inteira com autenticação JWT: cadastro e login, permissões por perfil, ciclo completo de promoções e cupons,
  dashboard e **concorrência** (resgates simultâneos nunca ultrapassam o limite; duplo clique e uso duplo são barrados).
  Exigem o **Docker em execução**. Os testes nunca usam o banco do Neon.