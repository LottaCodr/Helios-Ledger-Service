package com.helios.ledger.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.Duration;

/**
 * Time is a dependency, not a call to {@code Instant.now()} hidden inside the domain.
 * Services receive a {@link Clock} so that tests can control it and the service is deterministic.
 */
@Configuration
class ApplicationConfig {

    @Bean
    Clock clock() {
        // Postgres stores timestamp(6); truncating in the clock keeps the instants the application
        // reports identical to the instants that are persisted, to the microsecond.
        return Clock.tick(Clock.systemUTC(), Duration.ofNanos(1_000));
    }
}
