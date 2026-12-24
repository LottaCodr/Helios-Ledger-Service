# Helios Ledger Service

A **ledger and money-movement API** in Java 21 / Spring Boot. Transfers have two journal legs;
deposits and withdrawals currently have one, so this is not yet a fully balanced general ledger.
It is deliberately narrow: accounts, deposits, withdrawals, transfers, a journal you can query and
reconcile, and the failure semantics that keep money correct when requests are retried, duplicated or
run concurrently.

- **56 tests**, all green: domain rules, use cases against fakes, ArchUnit fitness functions,
  full-stack HTTP tests over real security and a real database, plus concurrency tests that try to
  break the balance invariant.
- **No mocks of the thing under test**: the API tests speak HTTP to a running server; the use-case
  tests use hand-written fakes with real state.

---

## 1. What I was doing here, in one line

> My role on this build: **the engineer who owns the service end to end** — domain modelling,
> application design, the API contract, persistence, security, tests, packaging and the operational
> story — i.e. a senior/lead backend engineer acting as a one-person team, writing the code the way
> I would want to receive it in a review.

## 2. Stack (and why each piece is there)

| Concern | Choice | Why this and not the alternative |
|---|---|---|
| Language / runtime | **Java 21 (LTS)**, records, sealed-free simple types, virtual-thread-ready | Long-term support; records make value objects (`Money`, ids, DTOs) free of boilerplate |
| Framework | **Spring Boot 4.2.0** (Spring Framework 7.1) | Current stable line; Spring MVC + Security 7 + Hibernate 7 are all first-class |
| Architecture | **Hexagonal (ports & adapters)** | The money rules must survive framework changes — see [ADR 0002](docs/adr/0002-hexagonal-architecture.md) |
| Persistence | **Spring Data JPA / Hibernate 7**, PostgreSQL in production | Balances need ACID and row locks; the ledger is relational by nature |
| Schema | **Flyway** migrations, `ddl-auto: validate` | The database schema is a reviewed artefact, and the app fails at start-up if code and schema disagree |
| API | REST + **RFC 9457 `application/problem+json`**, OpenAPI 3.1 contract ([`openapi.yaml`](src/main/resources/static/openapi.yaml)) | One predictable error shape with a stable machine-readable `code` |
| Auth | **OAuth2 resource server**, JWT (HS256 here, JWKS in production), scope-based | The service verifies tokens, it does not issue them; scopes are enforced per endpoint with `@PreAuthorize` |
| Money type | **`long` minor units + ISO-4217** | Exactness and reproducibility — see [ADR 0001](docs/adr/0001-money-as-integer-minor-units.md) |
| Events | **Transactional outbox** + pluggable publisher | No dual write, at-least-once delivery — see [ADR 0005](docs/adr/0005-transactional-outbox.md) |
| Observability | Actuator health/metrics, Micrometer counters, correlation ids in MDC + response header + error bodies | Every incident starts with "which request was that?" |
| Tests | JUnit 6, AssertJ, **ArchUnit**, `java.net.http` for real HTTP | Architecture rules and real HTTP, not a mocked filter chain |
| Build / delivery | Maven wrapper, multi-stage **Dockerfile** (non-root JRE), docker-compose, GitHub Actions | Reproducible locally and in CI without a local Maven install |

Nothing exotic was added for its own sake: no Lombok (records + explicit mappers), no MapStruct, no
service-discovery, no message broker. Each one is a dependency someone has to upgrade.

## 3. Architecture

```
            ┌─────────────────────────── adapters (in) ───────────────────────────┐
 HTTP ────▶ │ AccountController · FundsController · LedgerController              │
            │ SecurityConfig · CorrelationIdFilter · ApiExceptionHandler          │
            └───────────────────────────────┬───────────────────────────────────┘
                                            │ port.in  (AccountUseCase, FundsUseCase, LedgerQueryUseCase)
            ┌───────────────────────────────▼───────────────────────────────────┐
            │ application  AccountApplicationService · FundsApplicationService   │
            │              LedgerQueryApplicationService  ← @Transactional here  │
            └───────┬─────────────────────────────────────────────┬─────────────┘
                    │ port.out                                    │
            ┌───────▼──────────┐                        ┌─────────▼──────────┐
            │ persistence      │                        │ events             │
            │ JPA entities,    │                        │ LoggingIntegration │
            │ adapters, relay  │                        │ EventPublisher     │
            └───────┬──────────┘                        └────────────────────┘
                    │
            ┌───────▼──────────────────────────────────────────────────────────┐
            │ domain   Account · LedgerTransaction · LedgerEntry · Money        │
            │          invariants in the aggregate, zero framework imports      │
            └──────────────────────────────────────────────────────────────────┘
```

The arrow only ever points inwards, and that is **enforced by ArchUnit**, not by convention:
the build fails if the domain imports Spring/Jakarta/Jackson/Hibernate, if the application layer
imports an adapter, if a controller touches a repository, if a JPA entity escapes the persistence
adapter, or if `@Transactional` appears outside `application.service`.

```
src/main/java/com/helios/ledger
├── domain/{model,exception}            Account, LedgerTransaction, LedgerEntry, Money, ids, errors
├── application/
│   ├── port/in                         use-case interfaces + commands
│   ├── port/out                        repositories, outbox, principal, event publisher
│   ├── model                           PageResult, EntryTotals, MoneyMovementResult, fingerprints
│   └── service                         the three application services (transaction boundary)
├── adapter/in/web                      controllers, DTOs, mapper, security, error handling
├── adapter/out/persistence            JPA entities, Spring Data repositories, adapters, outbox relay
├── adapter/out/events                 reference event publisher
└── config                             Clock bean
```

### Data model

```
account(id, tenant_id, owner_reference, currency, balance_minor, status, version, created_at, updated_at)
ledger_transaction(id, tenant_id, type, source_account_id?, target_account_id?, amount_minor,
                   currency, idempotency_key, request_fingerprint, description, occurred_at)
                   UNIQUE (tenant_id, idempotency_key)          ← exactly-once effect
                   CHECK  (shape matches type; amount > 0)
                   CHECK  (source <> target for transfers)
ledger_entry(id, tenant_id, transaction_id, account_id, direction, amount_minor, currency, occurred_at)
                   append-only journal: 1 leg for deposit/withdrawal, 2 legs for a transfer
outbox_event(id, tenant_id, aggregate_type, aggregate_id, event_type, payload, occurred_at,
             published_at, attempts)
```

`account.balance_minor >= 0` is a database `CHECK` as well as a domain rule — defence in depth, and
the constraint is the thing that survives a rogue script.

## 4. Features

**Accounts**
- open (`POST /api/v1/accounts`), read, list with pagination and status filter
- lifecycle `ACTIVE → FROZEN → ACTIVE` and `→ CLOSED` (terminal; requires zero balance)
- frozen means *money may come in, not go out* — a compliance hold, not a dead account
- `GET /api/v1/accounts/{id}/reconciliation` compares the stored balance with the journal

**Money movement** (idempotency keys required; only transfers currently have two journal legs)
- `POST /api/v1/accounts/{id}/deposits`, `.../withdrawals`, `POST /api/v1/transfers`
- mandatory `Idempotency-Key`; replay returns the original transaction with `Idempotency-Replayed: true`
- re-using a key with a different intent → `409 IDEMPOTENCY_KEY_REUSED` (never a silent replay)
- no overdraft, no cross-currency movement, no self-transfer
- post-movement balances returned in the receipt

**Journal**
- `GET /api/v1/accounts/{id}/entries?from&to&page&size` — newest first
- `GET /api/v1/transactions/{id}` — the transaction with every leg

**Cross-cutting**
- tenancy from the JWT `tenant_id` claim; every query is tenant-scoped, and another tenant's id is
  indistinguishable from a non-existent one (`404`, not `403`)
- scopes: `ledger:read`, `ledger:write`, `ledger:admin`
- error contract: `{type,title,status,detail,code,traceId,errors[]}` with stable codes
- `X-Correlation-Id` accepted or generated, echoed in response and error bodies and in the log MDC
- metrics: `ledger.movements{type,outcome}`; health probes for Kubernetes

## 5. The design decision I would defend in a code review

> **Balances change under pessimistic row locks acquired in ascending account-id order — not under
> optimistic `@Version` retries.**

Full write-up: [ADR 0004](docs/adr/0004-pessimistic-locking-with-ordered-acquisition.md). The short
version:

- the invariant (`balance >= amount`) must be decided **against the state it is written against**.
  With optimistic locking the decision is made on a snapshot that is already stale, so contention
  turns one operation into N read-decide-write round trips and N rollbacks — precisely when the
  system is already struggling;
- the invariant stays in the aggregate where it can be unit-tested, instead of migrating into a
  `where balance >= :amount` clause that no reviewer can trace back to a business rule;
- `A→B` and `B→A` transfers are deadlock-free **structurally**, because both transactions queue on
  the same row first. `ConcurrentMovementTest` fires opposite transfers at the same pair of accounts
  and fails the build if anyone breaks that ordering.

The honest cost, also documented there: throughput per account is bounded by lock hold time, and a
hot settlement account would need batching, an actor per account, or a fold-over-an-append-only-log
model. Those are adapter/application changes; the domain would not move.

Two runners-up worth mentioning because they are the other decisions reviewers push back on:
idempotency enforced by a **unique constraint on the journal** rather than an
idempotency-record cache ([ADR 0003](docs/adr/0003-idempotency-enforced-by-unique-constraint.md)),
and **`long` minor units** instead of `BigDecimal` ([ADR 0001](docs/adr/0001-money-as-integer-minor-units.md)).

## 6. Run it

### Fastest: in-memory database, no Docker

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

Then, in a second shell:

```bash
export TOKEN=$(./scripts/mint-token.sh tenant-demo)

# 1. open two accounts
ACC_1=$(curl -s -X POST localhost:8080/api/v1/accounts \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"ownerReference":"customer-1","currency":"NGN"}' | python3 -c 'import json,sys;print(json.load(sys.stdin)["id"])')
ACC_2=$(curl -s -X POST localhost:8080/api/v1/accounts \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"ownerReference":"customer-2","currency":"NGN"}' | python3 -c 'import json,sys;print(json.load(sys.stdin)["id"])')

# 2. fund the first account (Idempotency-Key is mandatory)
curl -s -X POST "localhost:8080/api/v1/accounts/$ACC_1/deposits" \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: demo-deposit-0001' -d '{"amountMinor":100000}'

# 3. transfer, then retry the *same* request — the money moves once, the response says replayed
curl -s -X POST localhost:8080/api/v1/transfers \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: demo-transfer-0001' \
  -d "{\"sourceAccountId\":\"$ACC_1\",\"targetAccountId\":\"$ACC_2\",\"amountMinor\":40000}"

# 4. prove the books balance
curl -s "localhost:8080/api/v1/accounts/$ACC_1/reconciliation" -H "Authorization: Bearer $TOKEN"
```

### Full stack with PostgreSQL

```bash
docker compose up --build        # service on :8080, postgres on :5432
```

### Tests

```bash
./mvnw verify                    # everything; no Docker, no external services
./mvnw test -Dtest=AccountTest   # just the domain rules
```

### Configuration

| Variable | Default | Notes |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/ledger` | |
| `DB_USERNAME` / `DB_PASSWORD` | `ledger` / *(required)* | Inject the password from a secret manager; local Compose supplies a development-only value |
| `DB_POOL_SIZE` | `10` | Must exceed peak concurrent movements per instance (row locks hold a connection) |
| `JWT_HMAC_SECRET` | *(none — start-up fails)* | ≥ 32 bytes; required, deliberately no fallback |
| `JWT_ISSUER` | `helios-identity` | Validated on every token |
| `OUTBOX_RELAY_ENABLED` | `false` | Default publisher only logs; enable it only for local development until durable delivery is configured |

## 7. Test strategy

| Layer | Tests | What it proves |
|---|---|---|
| Domain (`AccountTest`, `MoneyTest`) | 19 | every invariant, without a framework: no overdraft, currency match, frozen semantics, closing rules, exact arithmetic |
| Application (`FundsApplicationServiceTest`) | 8 | use cases against stateful fakes: double-entry legs, idempotent replay, key abuse, tenant isolation, "nothing persisted on failure" |
| Architecture (`HexagonalArchitectureTest`) | 7 | the dependency rules cannot erode |
| HTTP (`AccountAndJournalApiTest`, `MoneyMovementApiTest`) | 19 | the real contract: status codes, problem documents, scopes, 401/403/404/409/400, replay header, pagination envelope |
| Concurrency (`ConcurrentMovementTest`) | 3 | Parallel withdrawal, duplicate-key replay, and opposite-transfer scenarios |
| Outbox (`OutboxRelayTest`) | 1 | the event is written in the movement transaction and the test relay marks it published |

API tests run against the **production Flyway migrations** on H2 in PostgreSQL mode by default.
CI also runs the suite with PostgreSQL 17; `ddl-auto: validate` checks the schema in both cases.
Each test uses its own tenant. The PostgreSQL job has been configured but must pass before release.

## 8. Deliberately out of scope (and what I would do next)

Naming these is part of the design, not an omission:

- **No FX / multi-currency transfers.** Cross-currency movement needs a rate source, a spread owner
  and a rounding policy — a product decision, not a refactor.
- **No Kafka.** The outbox is broker-agnostic; the publisher is one class away. Adding Kafka before
  there is a consumer is infrastructure without a customer.
- **No rate limiting / WAF.** Belongs at the gateway; doing it per instance is a false sense of
  safety.
- **No cursor pagination.** `OFFSET` is fine at these volumes; `(occurred_at, id)` keyset paging is a
  drop-in change in the adapter when a tenant grows.
- **No holds/pending states, no fees, no interest.** The journal is ready for them (that is why
  entries are append-only and the transaction owns its legs).
- **No distributed tracing backend.** Correlation ids are already threaded through MDC and every
  error body; adding OpenTelemetry is configuration, not design.
- **No load test.** The concurrency tests prove correctness, not throughput; a k6/Gatling run against
  a hot account is the next honest measurement.

## 9. Production checklist for this service

- [ ] `JWT_HMAC_SECRET` from a secret manager; move to asymmetric keys + JWKS so verifiers hold no secret
- [ ] Read-only DB replica for the query endpoints (`ledger:read` traffic is the volume)
- [ ] Alert on `ledger.movements{outcome="replayed"}` spikes (client retry storms) and on
      `IDEMPOTENCY_REQUEST_IN_PROGRESS` rate (real contention or a stuck transaction)
- [ ] Alert on oldest unpublished `outbox_event` age
- [ ] Run `GET .../reconciliation` for every account nightly; page on `balanced=false`
- [ ] Backup/restore drill; the journal is the source of truth for balances
- [ ] Point-in-time recovery + `pg_stat_statements` before the first hot account

## 10. Repository map

```
pom.xml · mvnw · .mvn            build (Maven wrapper, no local Maven needed)
Dockerfile · docker-compose.yml  non-root multi-stage image + PostgreSQL stack
.github/workflows/ci.yml         ./mvnw verify on every push and PR + image build
docs/adr/*.md                    the five decisions above, with trade-offs
scripts/mint-token.sh            dev HS256 token for manual testing
src/main/resources/db/migration  Flyway schema (the database contract)
src/main/resources/static/openapi.yaml  HTTP contract
```

## Operator console

The repository includes a **read-only** React/Vite console for listing accounts, inspecting
account journal entries and transaction details, and running the existing internal balance check.
It does not create accounts or initiate transfers. It shows only data returned by the API and
requires a bearer token with `ledger:read` scope. Tokens are kept in memory only; refreshing or
disconnecting clears the token. Use trusted devices and HTTPS when deploying the console.

For local development, start the ledger API as described above, then in another terminal run:

```bash
cd frontend
npm ci
npm run dev
```

Open the Vite URL under `/console/`. Requests to `/api` are proxied to
`http://127.0.0.1:8080` by default; set `LEDGER_API_ORIGIN` when starting Vite to change the
server-side proxy target. The browser uses same-origin relative API paths, not localhost. Vite's
host allowlist is open for local preview environments; restrict network access to the development
server. For a local token, follow the existing `scripts/mint-token.sh` instructions and paste its
output into the console. Do not use the local development signing secret in production.

`npm test` checks formatting and API utilities; `npm run build` builds static assets in
`frontend/dist`. The Docker build embeds these assets into Spring Boot at `/console/`. A plain Maven
build does not build the frontend: to embed it without Docker, run `npm ci && npm run build` in
`frontend`, then copy the contents of `frontend/dist/` to
`src/main/resources/static/console/` before packaging. Do not commit those generated assets.
The console files are public, while every ledger API request is still authenticated and authorized
by Spring Security. The reconciliation view is an internal balance-versus-journal comparison,
not external bank reconciliation. Its account and journal reads use a repeatable-read transaction.

### Current production limitations and rollout

The default outbox relay is disabled: the only included publisher writes to logs, so enabling it
marks events as published without delivering them to a durable downstream system. Existing events
previously marked published by that publisher cannot be assumed delivered; inventory and reconcile
them with downstream consumers before any replay. Do not automatically reset publication state.

Idempotency is rechecked after account locks, preventing a concurrent duplicate on the same accounts
from failing only because the first request consumed the available balance. Different-account
requests with the same key can still race, and replayed responses do not include the original
post-movement balances. The unique constraint prevents both conflicting journal records from
committing, but this is not a complete key-reservation and response-replay implementation.

For existing ledger data, **do not rewrite or backfill financial history automatically**. A
production rollout of balanced clearing accounts needs an agreed chart of accounts, ownership of
external settlement and opening balances, a verified historical mapping, reconciliation, an
approved migration, backup/restore and rollback plans. A practical target is per-tenant, per-currency
clearing accounts with balanced entries for new external movements and explicitly linked migration
entries; this gives every movement a counterparty without inventing an external bank balance.
Independent accounting review and reconciliation must precede activation. Until then, the existing
single-sided external movements remain unchanged.

Recommended integrations are standards-based OIDC authorization-code flow with PKCE and JWKS
validation for production identity, and a transactional outbox feeding a durable broker via CDC
or an appropriately leased relay, with event IDs and idempotent consumers. These need an actual
issuer, client registration, broker, operational ownership, and deployment secrets; none are
configured by this repository. The current token-entry UI and logging publisher are not substitutes.
