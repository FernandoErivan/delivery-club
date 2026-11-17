# Clube Delivery — API
<div align="center">

[Demo API](https://delivery-club.onrender.com/swagger-ui/index.html#/)

</div>

> **⚠️ Atenção (Plano Gratuito):** Esta API está hospedada em um servidor gratuito.Logo a primeira requisição após um período de inatividade pode levar **entre 30 a 50 segundos**. Após isso, ela responde normalmente.

---
Clube de promoções para uma plataforma de entregas. Back-end em **Java 21 + Spring Boot**, banco **PostgreSQL** e Front-end em **React + TypeScript**.

## Endpoints

| Método | Rota | Acesso |
|---|---|---|
| POST | `/api/auth/register` | público |
| POST | `/api/auth/login` | público |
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

O administrador inicial é criado na primeira inicialização com `ADMIN_EMAIL` e `ADMIN_PASSWORD`.

Regras das promoções: desconto percentual de 1 a 100; término posterior ao início; `maxRedemptions` vazio = ilimitado.
Datas em ISO-8601 (ex.: `2026-12-31T23:59:59Z`). O status `EXPIRED` é calculado: uma promoção `ACTIVE` com prazo vencido é
tratada como expirada. Um estabelecimento com promoções vinculadas não pode ser excluído (409).

Regras dos cupons (todas validadas no servidor): um cupom por usuário e promoção (também garantido por `UNIQUE` no banco);
resgate só em promoções ativas, no período e com saldo (o contador é atualizado de forma atômica, sem estourar o limite mesmo
com requisições simultâneas); cupom usado uma única vez e somente por quem resgatou; promoção pausada ou vencida bloqueia o uso.
O status `EXPIRED` do cupom é calculado a partir do prazo da promoção. Promoções com cupons resgatados não podem ser excluídas (pause-as).

Exemplo:
```bash
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"admin@clubedelivery.com","password":"SUA_SENHA"}' | jq -r .accessToken)

curl -X POST http://localhost:8080/api/establishments \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"name":"Pizzaria Napoli","description":"Forno a lenha","category":"Pizza"}'
```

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