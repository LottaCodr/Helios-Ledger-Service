# ADR 0001 — Money is an integer in minor units, never a decimal

- **Status:** accepted
- **Date:** 2026-12-16
- **Deciders:** platform engineering

## Context

A ledger that adds and subtracts money must be exact. The two candidate representations were
`BigDecimal` (as most banking tutorials suggest) and `long` minor units (kobo, cents).

`BigDecimal` looks natural but it moves three problems into the system:

1. **Scale drift.** `10.0`, `10.00` and `10.000` compare unequal with `equals`, so an amount that
   round-trips through JSON, a database column and a message payload can stop matching the amount
   that was validated.
2. **Rounding policy.** Every division (fees, FX, splitting a charge) needs a documented rounding
   mode. When the policy lives in five services, the sixth one uses `HALF_UP` and the difference
   shows up in reconciliation.
3. **Storage and wire format differ.** A `numeric(19,4)` column, a JSON number and a Java
   `BigDecimal` each have their own precision rules. Somebody eventually sends `1e2`.

## Decision

`Money` is `record Money(long minorUnits, Currency currency)`. It is the only money type in the
domain, the API, the storage layer and the events. Currency-specific scale (NGN = 2, JPY = 0,
KWD = 3) is resolved at the edges for display only, using `java.util.Currency`.

Arithmetic uses `Math.addExact`/`Math.subtractExact` so an overflow is a loud exception instead of
a silent wrap-around.

## Consequences

**Positive**

- Addition and subtraction are exact, associative and reproducible across JVM, Postgres and JSON.
- `Money` can be a `record`: value equality, immutability, thread safety, free `equals`/`hashCode`.
- The database column is `bigint` — 9.2 × 10^18 kobo, i.e. no practical ceiling — and it is indexed
  and comparable without casting.
- Any rounding decision is forced to the boundary where it belongs, and shows up in review.

**Negative**

- Every client integration must speak minor units; a front-end that expects `12.34` needs one
  multiplication. This is documented in the OpenAPI contract and covered by tests.
- Amounts are not human-readable in a raw payload. `Money.toDisplayString()` exists for logs and
  problem details, and nothing else may use it for arithmetic.
