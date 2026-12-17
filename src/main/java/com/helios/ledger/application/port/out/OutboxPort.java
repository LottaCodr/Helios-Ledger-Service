package com.helios.ledger.application.port.out;

/**
 * Outbound port for reliable event publication.
 *
 * <p>Events are written to the outbox inside the same database transaction as the state change,
 * so an event can never be published for a movement that was rolled back, and a committed movement
 * is never silent. Delivery to the broker is at-least-once and happens after commit.
 */
public interface OutboxPort {

    void append(DomainEvent event);
}
