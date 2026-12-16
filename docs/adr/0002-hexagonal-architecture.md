# ADR 0002 — Hexagonal architecture, enforced by the build

- **Status:** accepted
- **Date:** 2026-12-16

## Context

The service has exactly one reason to be interesting: the money rules. Everything else — HTTP,
JWT verification, JPA, the outbox poller — is replaceable plumbing. The usual outcome of a Spring
codebase is the opposite: business rules end up spread across controllers, `@Service` classes and
Hibernate entities, and then every framework upgrade is a rewrite of the rules.

## Decision

Three layers with a one-way dependency rule:

```
adapter.in.web ──┐                       ┌── adapter.out.persistence
                 ├──▶ application ▶ domain ◀── adapter.out.events
adapter.in.*  ───┘        │                                  ▲
                          └── ports (in/out) ────────────────┘
```

- `domain` — aggregates, value objects, invariants. Plain Java + JDK only. No Spring, no Jakarta,
  no Jackson, no Lombok.
- `application` — use cases. Depends on `domain` and on interfaces (`port.in`, `port.out`) only.
  Owns the transaction boundary.
- `adapter.in.*` / `adapter.out.*` — HTTP, JPA, events. Depend on the ports; never on each other.

Persistence entities live inside `adapter.out.persistence` and are mapped by hand. The domain never
sees a `@Entity`.

The rules are **executable**: `HexagonalArchitectureTest` (ArchUnit) fails the build if the domain
imports `org.springframework..`, if an adapter is imported from `application`, if a controller
touches a repository, if a JPA entity leaks outside the persistence adapter, or if `@Transactional`
appears anywhere except the application services.

## Consequences

**Positive**

- 26 of the tests are pure-JVM domain tests that run in tens of milliseconds and need no database.
- Swapping the transport (HTTP today, a queue consumer tomorrow) or the store (JPA today, a
  document store later) is a new adapter, not a refactor of the rules.
- The dependency rule makes review questions concrete: "should this class know that?".

**Negative**

- More types than a classic layered design: commands, ports, DTOs, entities, mappers. Roughly 30 %
  more files.
- Two mappings (domain ⇄ entity, domain ⇄ DTO) must be maintained by hand.
- Junior contributors need the rule explained once; the ArchUnit test is what makes it stick.

We accepted the extra indirection deliberately for the one part of the system where correctness is
more expensive than typing.
