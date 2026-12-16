package com.helios.ledger.adapter.out.events;

import com.helios.ledger.application.port.out.IntegrationEvent;
import com.helios.ledger.application.port.out.IntegrationEventPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Reference implementation of the outbound event port.
 *
 * <p>Swap this single class for a Kafka/SNS/webhook adapter and the application layer does not
 * change: it only knows {@link IntegrationEventPublisher}. Kept as the default so the service is
 * runnable and observable without a broker.
 */
@Component
class LoggingIntegrationEventPublisher implements IntegrationEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(LoggingIntegrationEventPublisher.class);

    @Override
    public void publish(IntegrationEvent event) {
        log.info("event published id={} type={} aggregate={}/{} tenant={} payload={}",
                event.eventId(), event.eventType(), event.aggregateType(), event.aggregateId(),
                event.tenantId(), event.payloadJson());
    }
}
