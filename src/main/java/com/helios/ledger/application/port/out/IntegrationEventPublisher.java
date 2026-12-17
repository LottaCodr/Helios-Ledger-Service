package com.helios.ledger.application.port.out;

/** Outbound port for delivering outbox records to the outside world (broker, webhook, ...). */
public interface IntegrationEventPublisher {

    void publish(IntegrationEvent event);
}
