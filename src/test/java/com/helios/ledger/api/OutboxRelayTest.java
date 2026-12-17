package com.helios.ledger.api;

import com.helios.ledger.adapter.out.persistence.OutboxRelay;
import com.helios.ledger.support.ApiIntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The outbox is the reason a movement and its event can never disagree. This test proves the two
 * halves: the event is written in the same transaction, and the relay publishes it exactly once.
 */
class OutboxRelayTest extends ApiIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private OutboxRelay outboxRelay;

    @Test
    @DisplayName("a movement writes an unpublished event that the relay then publishes once")
    void eventIsWrittenThenPublishedOnce() {
        String accountId = api.post("/api/v1/accounts",
                        Map.of("ownerReference", "customer-1", "currency", "NGN"))
                .json().path("id").asString();

        api.post("/api/v1/accounts/" + accountId + "/deposits", Map.of("amountMinor", 5_000), "outbox-key-1");

        Map<String, Object> stored = jdbcTemplate.queryForMap(
                "select event_type, published_at from outbox_event where tenant_id = ?", tenant);
        assertThat(stored.get("event_type")).isEqualTo("money.deposited");
        assertThat(stored.get("published_at")).as("written inside the movement transaction, not yet published").isNull();

        outboxRelay.publishPending();

        Map<String, Object> published = jdbcTemplate.queryForMap(
                "select published_at, attempts from outbox_event where tenant_id = ?", tenant);
        assertThat(published.get("published_at")).isNotNull();
        assertThat(((Number) published.get("attempts")).intValue()).isEqualTo(1);

        outboxRelay.publishPending();
        Map<String, Object> afterSecondRun = jdbcTemplate.queryForMap(
                "select attempts from outbox_event where tenant_id = ?", tenant);
        assertThat(((Number) afterSecondRun.get("attempts")).intValue())
                .as("an already published event is never republished")
                .isEqualTo(1);
    }
}
