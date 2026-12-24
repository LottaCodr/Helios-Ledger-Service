package com.helios.ledger.api;

import com.helios.ledger.application.port.in.FundsUseCase;
import com.helios.ledger.application.port.in.TransferCommand;
import com.helios.ledger.application.port.in.WithdrawalCommand;
import com.helios.ledger.domain.exception.InsufficientFundsException;
import com.helios.ledger.support.ApiIntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The tests that a single-threaded suite cannot give you: real concurrent callers hitting the same
 * rows through the real transaction manager and the real database.
 */
class ConcurrentMovementTest extends ApiIntegrationTest {

    private static final int THREADS = 20;

    @Autowired
    private FundsUseCase fundsUseCase;

    @Test
    @DisplayName("20 simultaneous withdrawals can never overdraw the account")
    void concurrentWithdrawalsCannotOverdraw() throws Exception {
        String accountId = openAccount();
        deposit(accountId, 500_000, "concurrency-seed-1");

        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger refused = new AtomicInteger();
        List<Throwable> unexpected = java.util.Collections.synchronizedList(new ArrayList<>());

        runConcurrently(THREADS, index -> () -> {
            try {
                fundsUseCase.withdraw(new WithdrawalCommand(
                        com.helios.ledger.domain.model.AccountId.of(java.util.UUID.fromString(accountId)),
                        50_000, "concurrent-withdrawal-" + index, null));
                succeeded.incrementAndGet();
            } catch (InsufficientFundsException ex) {
                refused.incrementAndGet();
            } catch (RuntimeException ex) {
                unexpected.add(ex);
            }
            return null;
        });

        assertThat(unexpected).as("no unexpected failures: %s", unexpected).isEmpty();
        assertThat(succeeded.get()).as("exactly ten withdrawals fit in the balance").isEqualTo(10);
        assertThat(refused.get()).isEqualTo(10);
        assertThat(api.get("/api/v1/accounts/" + accountId).json().path("balanceMinor").asLong()).isZero();
        assertThat(api.get("/api/v1/accounts/" + accountId + "/reconciliation").json().path("balanced").asBoolean())
                .isTrue();
        assertThat(api.get("/api/v1/accounts/" + accountId + "/entries?size=100").json().path("totalElements").asLong())
                .as("one seed deposit plus ten withdrawals")
                .isEqualTo(11);
    }

    @Test
    @DisplayName("concurrent duplicate withdrawals replay instead of failing on the depleted balance")
    void concurrentDuplicateWithdrawalReplays() throws Exception {
        String accountId = openAccount();
        deposit(accountId, 50_000, "duplicate-seed-1");
        AtomicInteger committed = new AtomicInteger();
        AtomicInteger replayed = new AtomicInteger();
        runConcurrently(THREADS, index -> () -> {
            var result = fundsUseCase.withdraw(new WithdrawalCommand(
                    com.helios.ledger.domain.model.AccountId.of(java.util.UUID.fromString(accountId)),
                    50_000, "duplicate-withdrawal-1", null));
            if (result.replayed()) replayed.incrementAndGet();
            else committed.incrementAndGet();
            return null;
        });
        assertThat(committed.get()).isEqualTo(1);
        assertThat(replayed.get()).isEqualTo(THREADS - 1);
        assertThat(api.get("/api/v1/accounts/" + accountId).json().path("balanceMinor").asLong()).isZero();
        assertThat(api.get("/api/v1/accounts/" + accountId + "/entries?size=100")
                .json().path("totalElements").asLong()).isEqualTo(2);
    }

    @Test
    @DisplayName("opposite transfers between the same accounts do not deadlock")
    void oppositeTransfersDoNotDeadlock() throws Exception {
        String first = openAccount();
        String second = openAccount();
        deposit(first, 100_000, "concurrency-seed-2");
        deposit(second, 100_000, "concurrency-seed-3");

        runConcurrently(16, index -> () -> {
            boolean forward = index % 2 == 0;
            fundsUseCase.transfer(new TransferCommand(
                    com.helios.ledger.domain.model.AccountId.of(java.util.UUID.fromString(forward ? first : second)),
                    com.helios.ledger.domain.model.AccountId.of(java.util.UUID.fromString(forward ? second : first)),
                    1_000, "concurrent-transfer-" + index, "ping-pong"));
            return null;
        });

        long firstBalance = api.get("/api/v1/accounts/" + first).json().path("balanceMinor").asLong();
        long secondBalance = api.get("/api/v1/accounts/" + second).json().path("balanceMinor").asLong();

        assertThat(firstBalance + secondBalance)
                .as("money is conserved across concurrent transfers")
                .isEqualTo(200_000);
        assertThat(api.get("/api/v1/accounts/" + first + "/reconciliation").json().path("balanced").asBoolean()).isTrue();
        assertThat(api.get("/api/v1/accounts/" + second + "/reconciliation").json().path("balanced").asBoolean()).isTrue();
    }

    private void runConcurrently(int threads, java.util.function.IntFunction<Callable<Void>> taskFactory)
            throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch startLine = new CountDownLatch(1);
        try {
            List<Future<Void>> futures = new ArrayList<>();
            for (int index = 0; index < threads; index++) {
                Callable<Void> task = taskFactory.apply(index);
                futures.add(executor.submit(() -> {
                    authenticate();
                    startLine.await(10, TimeUnit.SECONDS);
                    try {
                        return task.call();
                    } finally {
                        SecurityContextHolder.clearContext();
                    }
                }));
            }
            startLine.countDown();
            for (Future<Void> future : futures) {
                future.get(60, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }
    }

    /** The test threads are not inside an HTTP request, so they carry their own principal. */
    private void authenticate() {
        Instant now = Instant.now();
        Jwt jwt = Jwt.withTokenValue("concurrency-test-token")
                .header("alg", "HS256")
                .subject("load-test")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .claim("tenant_id", tenant)
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(
                jwt, List.of(new SimpleGrantedAuthority("SCOPE_ledger:write")), "load-test"));
    }

    private String openAccount() {
        return api.post("/api/v1/accounts", Map.of("ownerReference", "customer-1", "currency", "NGN"))
                .json().path("id").asString();
    }

    private void deposit(String accountId, long amountMinor, String key) {
        api.post("/api/v1/accounts/" + accountId + "/deposits", Map.of("amountMinor", amountMinor), key);
    }
}
