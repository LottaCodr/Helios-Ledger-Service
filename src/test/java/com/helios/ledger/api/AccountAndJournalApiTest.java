package com.helios.ledger.api;

import com.helios.ledger.support.ApiResponse;
import com.helios.ledger.support.JwtTestTokens;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AccountAndJournalApiTest extends LedgerApiTestBase {

    @Test
    @DisplayName("POST /accounts creates an active, empty account and returns its location")
    void opensAccount() {
        ApiResponse response = api.post("/api/v1/accounts",
                Map.of("ownerReference", "customer-1", "currency", "NGN"));

        assertThat(response.status()).isEqualTo(201);
        assertThat(response.header("Location")).startsWith("/api/v1/accounts/");
        assertThat(response.json().path("balanceMinor").asLong()).isZero();
        assertThat(response.json().path("status").asString()).isEqualTo("ACTIVE");
        assertThat(response.json().path("currency").asString()).isEqualTo("NGN");
    }

    @Test
    @DisplayName("a deposit and a withdrawal update the balance and keep the journal balanced")
    void movementsKeepJournalBalanced() {
        String accountId = openAccount();

        assertThat(deposit(accountId, 50_000, "dep-key-1").status()).isEqualTo(201);
        assertThat(withdraw(accountId, 20_000, "wd-key-1").status()).isEqualTo(201);

        ApiResponse account = api.get("/api/v1/accounts/" + accountId);
        assertThat(account.json().path("balanceMinor").asLong()).isEqualTo(30_000);

        ApiResponse reconciliation = api.get("/api/v1/accounts/" + accountId + "/reconciliation");
        assertThat(reconciliation.json().path("balanced").asBoolean()).isTrue();
        assertThat(reconciliation.json().path("ledgerBalance").path("amountMinor").asLong()).isEqualTo(30_000);
        assertThat(reconciliation.json().path("entryCount").asLong()).isEqualTo(2);

        ApiResponse entries = api.get("/api/v1/accounts/" + accountId + "/entries?size=10");
        assertThat(entries.json().path("items")).hasSize(2);
        assertThat(entries.json().path("totalElements").asLong()).isEqualTo(2);
        assertThat(entries.json().path("items").get(0).path("direction").asString())
                .as("newest entry first")
                .isEqualTo("DEBIT");
    }

    @Test
    @DisplayName("a transfer posts exactly two legs and the transaction can be retrieved")
    void transferPostsBothLegs() {
        String source = openAccount();
        String target = openAccount();
        deposit(source, 100_000, "dep-key-2");

        ApiResponse transfer = api.post("/api/v1/transfers", Map.of(
                "sourceAccountId", source,
                "targetAccountId", target,
                "amountMinor", 40_000,
                "description", "rent"), "trf-key-1");

        assertThat(transfer.status()).isEqualTo(201);
        String transactionId = transfer.json().path("transactionId").asString();
        assertThat(transfer.header("Location")).isEqualTo("/api/v1/transactions/" + transactionId);

        assertThat(api.get("/api/v1/accounts/" + source).json().path("balanceMinor").asLong()).isEqualTo(60_000);
        assertThat(api.get("/api/v1/accounts/" + target).json().path("balanceMinor").asLong()).isEqualTo(40_000);

        ApiResponse transaction = api.get("/api/v1/transactions/" + transactionId);
        assertThat(transaction.json().path("type").asString()).isEqualTo("TRANSFER");
        assertThat(transaction.json().path("entries")).hasSize(2);
        assertThat(transaction.json().path("entries").get(0).path("direction").asString()).isEqualTo("DEBIT");
        assertThat(transaction.json().path("entries").get(1).path("direction").asString()).isEqualTo("CREDIT");
    }

    @Test
    @DisplayName("accounts are listed with a stable pagination envelope")
    void listsAccountsWithPagination() {
        openAccount();
        openAccount();
        openAccount();

        ApiResponse page = api.get("/api/v1/accounts?page=0&size=2");

        assertThat(page.json().path("items")).hasSize(2);
        assertThat(page.json().path("totalElements").asLong()).isEqualTo(3);
        assertThat(page.json().path("totalPages").asInt()).isEqualTo(2);
        assertThat(page.json().path("hasNext").asBoolean()).isTrue();
    }

    @Test
    @DisplayName("another tenant cannot read the account and does not learn that it exists")
    void crossTenantReadIsNotFound() {
        String accountId = openAccount();
        String otherTenant = "tenant-" + java.util.UUID.randomUUID();

        ApiResponse response = new com.helios.ledger.support.ApiClient(port)
                .as(JwtTestTokens.readOnly(otherTenant))
                .get("/api/v1/accounts/" + accountId);

        assertThat(response.status()).isEqualTo(404);
        assertThat(response.json().path("code").asString()).isEqualTo("RESOURCE_NOT_FOUND");
    }

    @Test
    @DisplayName("an unknown account is a 404 problem, not a 500")
    void unknownAccountIsNotFound() {
        ApiResponse response = api.get("/api/v1/accounts/" + java.util.UUID.randomUUID());

        assertThat(response.status()).isEqualTo(404);
        assertThat(response.contentType()).contains("application/problem+json");
        assertThat(response.json().path("traceId").asString()).isNotBlank();
    }

}
