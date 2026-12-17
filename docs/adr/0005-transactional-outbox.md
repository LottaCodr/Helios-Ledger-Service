# ADR 0005 — Events are published through a transactional outbox

- **Status:** accepted
- **Date:** 2026-12-16

## Context

Downstream systems (notifications, analytics, risk) need to know that money moved. Publishing to a
broker inside the business transaction is the classic dual-write problem: the broker can accept an
event for a movement that then rolls back, or the movement can commit and the publish fail, leaving
a silent gap in the stream.

## Decision

Every movement writes a row to `outbox_event` **in the same transaction** as the balances and the
journal. A scheduled relay (`OutboxRelay`) claims a batch with `PESSIMISTIC_WRITE`, hands each
record to `IntegrationEventPublisher`, and stamps `published_at`.

The default publisher logs structured JSON, so the service is runnable and observable with no
broker. Replacing it with Kafka/SNS/webhooks is one class plus one dependency: the application layer
only knows the `IntegrationEventPublisher` port.

## Consequences

**Positive**

- No dual write: an event exists if and only if the movement committed.
- Delivery is at-least-once; the relay is idempotent, and consumers deduplicate on `eventId`.
- The outbox table doubles as an audit trail of what was published, when, and how many attempts.

**Negative**

- At-least-once, not exactly-once: consumers must be idempotent. This is stated in the event
  contract rather than pretended away.
- A poller adds latency (default 2 s) and a small amount of database load. Acceptable for
  notifications/analytics; if a consumer ever needs sub-second fan-out, move to CDC (Debezium) over
  the same table — the writers do not change.
- Unpublished rows grow if the relay is down; `ix_outbox_event_unpublished` keeps polling cheap, and
  a production deployment should alert on the age of the oldest unpublished row.
