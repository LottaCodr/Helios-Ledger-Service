package com.helios.ledger.api;

import com.helios.ledger.support.ApiIntegrationTest;
import com.helios.ledger.support.ApiResponse;

import java.util.Map;

/** Shared fixtures for the HTTP tests: open an account, seed it, spend from it. */
abstract class LedgerApiTestBase extends ApiIntegrationTest {

    protected String openAccount() {
        return api.post("/api/v1/accounts", Map.of("ownerReference", "customer-1", "currency", "NGN"))
                .json().path("id").asString();
    }

    protected ApiResponse deposit(String accountId, long amountMinor, String key) {
        return api.post("/api/v1/accounts/" + accountId + "/deposits",
                Map.of("amountMinor", amountMinor, "description", "seed"), key);
    }

    protected ApiResponse withdraw(String accountId, long amountMinor, String key) {
        return api.post("/api/v1/accounts/" + accountId + "/withdrawals",
                Map.of("amountMinor", amountMinor, "description", "spend"), key);
    }
}
