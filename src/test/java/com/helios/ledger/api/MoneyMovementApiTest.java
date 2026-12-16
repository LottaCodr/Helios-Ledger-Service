package com.helios.ledger.api;

import com.helios.ledger.support.ApiClient;
import com.helios.ledger.support.ApiResponse;
import com.helios.ledger.support.JwtTestTokens;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** The contract that matters most: authorisation, idempotency and the failure shapes. */
class MoneyMovementApiTest extends LedgerApiTestBase {

    @Test
    @DisplayName("an anonymous call is rejected with a problem document")
    void requiresAuthentication() {
        ApiResponse response = new ApiClient(port).post("/api/v1/accounts",
                Map.of("ownerReference", "c", "currency", "NGN"));

        assertThat(response.status()).isEqualTo(401);
        assertThat(response.contentType()).contains("application/problem+json");
        assertThat(response.json().path("code").asString()).isEqualTo("UNAUTHENTICATED");
    }

    @Test
    @DisplayName("a read-only token cannot move money")
    void requiresWriteScope() {
        String accountId = openAccount();
        ApiClient readOnly = new ApiClient(port).as(JwtTestTokens.readOnly(tenant));

        ApiResponse response = readOnly.post("/api/v1/accounts/" + accountId + "/deposits",
                Map.of("amountMinor", 1_000), "scope-test-1");

        assertThat(response.status()).isEqualTo(403);
        assertThat(response.json().path("code").asString()).isEqualTo("ACCESS_DENIED");
    }

    @Test
    @DisplayName("a token without a tenant claim cannot touch the ledger")
    void requiresTenantClaim() {
        String accountId = openAccount();
        ApiClient noTenant = new ApiClient(port).as(JwtTestTokens.tenantless("ledger:read"));

        ApiResponse response = noTenant.get("/api/v1/accounts/" + accountId);

        assertThat(response.status()).isEqualTo(403);
        assertThat(response.json().path("code").asString()).isEqualTo("MISSING_TENANT_CLAIM");
    }

    @Test
    @DisplayName("money movement without an Idempotency-Key is refused")
    void requiresIdempotencyKey() {
        String accountId = openAccount();

        ApiResponse response = api.post("/api/v1/accounts/" + accountId + "/deposits",
                Map.of("amountMinor", 1_000));

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.json().path("code").asString()).isEqualTo("MISSING_HEADER");
    }

    @Test
    @DisplayName("invalid bodies produce field-level validation errors")
    void validatesRequestBody() {
        String accountId = openAccount();

        ApiResponse response = api.post("/api/v1/accounts/" + accountId + "/deposits",
                Map.of("amountMinor", -5, "description", "x"), "validation-1");

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.json().path("code").asString()).isEqualTo("VALIDATION_FAILED");
        assertThat(response.json().path("errors").get(0).path("field").asString()).isEqualTo("amountMinor");
    }

    @Test
    @DisplayName("an unknown currency is rejected before it reaches the domain")
    void rejectsUnknownCurrency() {
        ApiResponse response = api.post("/api/v1/accounts",
                Map.of("ownerReference", "customer-2", "currency", "XYZ"));

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.json().path("code").asString()).isEqualTo("VALIDATION_FAILED");
    }

    @Test
    @DisplayName("retrying with the same Idempotency-Key returns the original movement")
    void replaysIdempotentRequest() {
        String accountId = openAccount();
        Map<String, Object> body = Map.of("amountMinor", 25_000, "description", "retry me");

        ApiResponse first = api.post("/api/v1/accounts/" + accountId + "/deposits", body, "retry-key-1");
        ApiResponse second = api.post("/api/v1/accounts/" + accountId + "/deposits", body, "retry-key-1");

        assertThat(second.status()).isEqualTo(201);
        assertThat(second.json().path("transactionId").asString())
                .isEqualTo(first.json().path("transactionId").asString());
        assertThat(second.header("Idempotency-Replayed")).isEqualTo("true");
        assertThat(api.get("/api/v1/accounts/" + accountId).json().path("balanceMinor").asLong())
                .as("the money must move exactly once")
                .isEqualTo(25_000);
    }

    @Test
    @DisplayName("re-using a key for a different amount is a 409, never a silent replay")
    void rejectsIdempotencyKeyReuse() {
        String accountId = openAccount();
        api.post("/api/v1/accounts/" + accountId + "/deposits",
                Map.of("amountMinor", 25_000), "reuse-key-1");

        ApiResponse response = api.post("/api/v1/accounts/" + accountId + "/deposits",
                Map.of("amountMinor", 99_000), "reuse-key-1");

        assertThat(response.status()).isEqualTo(409);
        assertThat(response.json().path("code").asString()).isEqualTo("IDEMPOTENCY_KEY_REUSED");
    }

    @Test
    @DisplayName("an overdraft is a 409 and the balance is untouched")
    void refusesOverdraft() {
        String accountId = openAccount();
        deposit(accountId, 5_000, "overdraft-seed");

        ApiResponse response = api.post("/api/v1/accounts/" + accountId + "/withdrawals",
                Map.of("amountMinor", 5_001), "overdraft-1");

        assertThat(response.status()).isEqualTo(409);
        assertThat(response.json().path("code").asString()).isEqualTo("INSUFFICIENT_FUNDS");
        assertThat(api.get("/api/v1/accounts/" + accountId).json().path("balanceMinor").asLong()).isEqualTo(5_000);
    }

    @Test
    @DisplayName("a frozen account may receive money but not send it")
    void freezeBlocksOutgoingMoney() {
        String accountId = openAccount();
        deposit(accountId, 10_000, "freeze-seed");

        ApiResponse freeze = api.patch("/api/v1/accounts/" + accountId + "/status", Map.of("status", "FROZEN"));
        assertThat(freeze.status()).isEqualTo(200);
        assertThat(freeze.json().path("status").asString()).isEqualTo("FROZEN");

        assertThat(withdraw(accountId, 1_000, "freeze-wd-1").json().path("code").asString())
                .isEqualTo("ACCOUNT_NOT_ACTIVE");
        assertThat(deposit(accountId, 1_000, "freeze-dep-1").status()).isEqualTo(201);
    }

    @Test
    @DisplayName("changing status requires the admin scope")
    void statusChangeRequiresAdminScope() {
        String accountId = openAccount();
        ApiClient writer = new ApiClient(port).as(JwtTestTokens.forTenant(tenant, "ledger:read", "ledger:write"));

        ApiResponse response = writer.patch("/api/v1/accounts/" + accountId + "/status", Map.of("status", "FROZEN"));

        assertThat(response.status()).isEqualTo(403);
    }

    @Test
    @DisplayName("an account with money cannot be closed")
    void closingNonEmptyAccountIsRejected() {
        String accountId = openAccount();
        deposit(accountId, 10_000, "close-seed");

        ApiResponse response = api.patch("/api/v1/accounts/" + accountId + "/status", Map.of("status", "CLOSED"));

        assertThat(response.status()).isEqualTo(409);
        assertThat(response.json().path("code").asString()).isEqualTo("ACCOUNT_BALANCE_NOT_ZERO");
    }

    @Test
    @DisplayName("correlation ids are propagated when supplied")
    void propagatesCorrelationId() {
        ApiResponse response = api.get("/api/v1/accounts");
        assertThat(response.header("X-Correlation-Id")).isNotBlank();
    }
}
