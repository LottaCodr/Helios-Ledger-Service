# ADR 0004 — Money moves under pessimistic row locks, acquired in a deterministic order

- **Status:** accepted
- **Date:** 2026-12-16
- **This is the decision I would defend in a code review.**

## Context

Two concurrent withdrawals of 60 000 kobo against a balance of 100 000 kobo must not both succeed.
Three standard options:

1. **Optimistic locking** (`@Version`): read, decide, write, and retry on `OptimisticLockingFailureException`.
2. **Conditional update**: `update account set balance = balance - :amt where id = :id and balance >= :amt`.
3. **Pessimistic row locks**: `select ... for update` on the accounts involved, then apply the
   aggregate's rules.

Optimistic locking is the reflexive Spring answer, and it is the wrong default here:

- the invariant (`balance >= amount`) is checked against a snapshot that is already stale when the
  write is rejected, so every conflict becomes a fresh read-decide-write round trip;
- retries are driven by contention, which is exactly when the system is already loaded. A hot
  account turns one logical operation into N database round trips and N JPA exception/rollback
  cycles, and rollbacks are the expensive part;
- a bounded retry policy has to be tuned per endpoint, and "how many retries" becomes a business
  decision nobody wants to own;
- the invariant lives in SQL (option 2), which is exactly where the domain rules stop being
  reviewable and start being untestable.

## Decision

Read-modify-write of a balance happens inside a single database transaction that first takes
`PESSIMISTIC_WRITE` row locks on every account it will touch, **in ascending account-id order**,
then lets the aggregate enforce its invariants against the locked state.

```java
// FundsApplicationService.transfer — one @Transactional unit of work
Map<AccountId, Account> locked = lockBoth(tenantId, sourceId, targetId); // sorted by id, then SELECT ... FOR UPDATE
Account source = locked.get(sourceId);
Account target = locked.get(targetId);

Money amount = Money.ofMinor(command.amountMinor(), source.currency());
source.debit(amount, now);   // InsufficientFundsException is decided against the *locked* balance
target.credit(amount, now);

transactions.save(LedgerTransaction.transfer(...)); // unique (tenant_id, idempotency_key)
outbox.append(event);                               // same transaction, no dual write
```

Ordered acquisition is not decoration: without it, `A→B` and `B→A` running concurrently hold one
lock each and wait forever. `ConcurrentMovementTest` fires opposite transfers at the same pair of
accounts and asserts both complete — that test is the regression guard for anyone who
"simplifies" the helper later.

`@Version` remains on the entity as a cheap second line of defence for paths that do not take a
lock (status changes), and an eventual `OptimisticLockingFailureException` is mapped to
`409 CONCURRENT_MODIFICATION` rather than a 500.

## Consequences

**Positive**

- The invariant is checked against the state it is actually written against: no retry loop, no lost
  update, no retry storm under contention.
- Contention is serialised in the database, which is where the row already lives; waiters queue
  instead of allocating work.
- Failure semantics are simple: one transaction either commits or throws a domain exception. A
  refused withdrawal leaves literally nothing behind (tested: balance, journal and outbox are all
  unchanged).
- Locks are held for the duration of a short, in-memory aggregate update — no I/O inside the lock.

**Negative / limits**

- **Throughput per account is bounded by lock hold time.** For consumer wallets this is fine; for a
  single hot settlement account it is not. The escape hatches are (a) batching many small movements
  into one lock acquisition, (b) an in-memory/actor per account, or (c) an append-only balance with
  periodic folding. All three are *inside* the adapter or the application layer — the domain does
  not change.
- Lock waiters consume a pooled connection. `DB_POOL_SIZE` must exceed peak concurrency per
  instance; with pessimistic locking a small pool is a throughput ceiling, so the pool is
  configured explicitly and the relationship is documented.
- A long-running transaction elsewhere can block the account. Deliberately no lock timeout: a
  timeout here would mean silently failing a valid payment. Deadlock (via mismatch of lock order)
  is prevented structurally instead.
- Requires a database with row locks (PostgreSQL). This is not portable to stores without them,
  which we accept: the ledger is relational by nature.
