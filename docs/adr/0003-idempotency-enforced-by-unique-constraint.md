# ADR 0003 — Idempotency is a unique constraint on the journal, not a cache

- **Status:** accepted
- **Date:** 2026-12-16

## Context

Every money-moving endpoint requires an `Idempotency-Key`. Clients retry: timeouts, mobile networks,
double-tapped buttons, queue redelivery. A duplicated debit is a customer-visible incident.

The common implementation is a separate `idempotency_record` table (or Redis) that stores the
request hash and the serialised response. It works, but it introduces a second source of truth and
two new failure modes:

- the movement commits and the idempotency record fails to write (now the key is free to be reused);
- the idempotency record commits and the movement fails (now the key is burned for nothing).

Cross-store consistency is then somebody's problem at 3 a.m.

## Decision

The journal transaction itself carries the idempotency key, and the database enforces
`unique (tenant_id, idempotency_key)`. There is no side table.

Flow for a money movement:

1. `SELECT` the transaction by `(tenant, key)`. If found, compare the stored **request fingerprint**
   (SHA-256 of the canonical intent). Same fingerprint → return the recorded result with
   `replayed=true`. Different fingerprint → `409 IDEMPOTENCY_KEY_REUSED`.
2. Otherwise apply the movement, append the journal transaction with that key, commit.
3. If a concurrent duplicate wins the race, the unique constraint fires. The loser rolls back and
   answers `409 IDEMPOTENCY_REQUEST_IN_PROGRESS` with `Retry-After: 1`. Its retry hits step 1 and
   replays the winner's result.

## Consequences

**Positive**

- "Exactly one movement per key" is guaranteed by the same ACID transaction that moves the money.
  There is no window in which the two can disagree, because there is nothing else to keep in sync.
- Replays are cheap and honest: they are read back from the journal, so the caller receives the
  real recorded transaction rather than a cached copy of a response body.
- A retry after a crash mid-request is safe: the movement either committed (replay) or it did not
  (retry runs it), and both paths are covered by tests.

**Negative**

- Replays cannot return the *current* balances, only the recorded movement: balances are omitted
  (`null`) in the replay payload. Documented in the OpenAPI contract; clients that need balances
  re-read the account.
- The key is scoped per tenant and per journal table; if a future write model does not create a
  journal row (e.g. account creation), it needs its own key column or does not get idempotency.
- Requires a request fingerprint to distinguish "same intent" from "key abuse" — one extra SHA-256
  per request, measured in microseconds.
