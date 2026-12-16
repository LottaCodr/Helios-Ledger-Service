package com.helios.ledger.application;

import com.helios.ledger.application.exception.IdempotencyKeyReuseException;
import com.helios.ledger.application.exception.ResourceNotFoundException;
import com.helios.ledger.application.model.MoneyMovementResult;
import com.helios.ledger.application.port.in.DepositCommand;
import com.helios.ledger.application.port.in.TransferCommand;
import com.helios.ledger.application.port.in.WithdrawalCommand;
import com.helios.ledger.application.service.FundsApplicationService;
import com.helios.ledger.domain.exception.AccountNotActiveException;
import com.helios.ledger.domain.exception.InsufficientFundsException;
import com.helios.ledger.domain.model.Account;
import com.helios.ledger.domain.model.AccountId;
import com.helios.ledger.domain.model.AccountStatus;
import com.helios.ledger.domain.model.EntryDirection;
import com.helios.ledger.domain.model.LedgerTransaction;
import com.helios.ledger.domain.model.Money;
import com.helios.ledger.support.FixedPrincipalProvider;
import com.helios.ledger.support.InMemoryAccountRepository;
import com.helios.ledger.support.InMemoryLedgerTransactionRepository;
import com.helios.ledger.support.RecordingOutbox;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Currency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Use-case tests against hand-written fakes: fast, deterministic and free of both a database and
 * mocking ceremony.
 */
class FundsApplicationServiceTest {

    private static final Currency NGN = Currency.getInstance("NGN");
    private static final Instant NOW = Instant.parse("2026-02-01T09:00:00Z");
    private static final String TENANT = "tenant-a";

    private InMemoryAccountRepository accounts;
    private InMemoryLedgerTransactionRepository transactions;
    private RecordingOutbox outbox;
    private FundsApplicationService service;
    private Account wallet;
    private Account savings;

    @BeforeEach
    void setUp() {
        accounts = new InMemoryAccountRepository();
        transactions = new InMemoryLedgerTransactionRepository();
        outbox = new RecordingOutbox();
        service = new FundsApplicationService(accounts, transactions, outbox,
                new FixedPrincipalProvider(TENANT), Clock.fixed(NOW, ZoneOffset.UTC), new SimpleMeterRegistry());
        wallet = accounts.save(Account.open(AccountId.random(), TENANT, "customer-1", NGN, NOW));
        savings = accounts.save(Account.open(AccountId.random(), TENANT, "customer-2", NGN, NOW));
    }

    @Test
    @DisplayName("a deposit credits the account, records a journal line and emits an event")
    void depositRecordsJournalAndEvent() {
        MoneyMovementResult result = service.deposit(new DepositCommand(wallet.id(), 50_000, "key-deposit-1", "salary"));

        assertThat(result.replayed()).isFalse();
        assertThat(accounts.findById(TENANT, wallet.id()).orElseThrow().balance()).isEqualTo(Money.ofMinor(50_000, NGN));
        assertThat(transactions.count()).isEqualTo(1);
        assertThat(outbox.events()).singleElement()
                .satisfies(event -> assertThat(event.eventType()).isEqualTo("money.deposited"));
    }

    @Test
    @DisplayName("a transfer moves money and writes both sides of the journal")
    void transferWritesDoubleEntry() {
        service.deposit(new DepositCommand(wallet.id(), 100_000, "key-deposit-2", null));

        MoneyMovementResult result = service.transfer(
                new TransferCommand(wallet.id(), savings.id(), 40_000, "key-transfer-1", "rent"));

        assertThat(accounts.findById(TENANT, wallet.id()).orElseThrow().balance()).isEqualTo(Money.ofMinor(60_000, NGN));
        assertThat(accounts.findById(TENANT, savings.id()).orElseThrow().balance()).isEqualTo(Money.ofMinor(40_000, NGN));

        LedgerTransaction transaction = transactions.findById(TENANT, result.transactionId()).orElseThrow();
        assertThat(transaction.entries()).hasSize(2);
        assertThat(transaction.entries())
                .extracting(entry -> entry.direction())
                .containsExactlyInAnyOrder(EntryDirection.DEBIT, EntryDirection.CREDIT);
        assertThat(transaction.entries().stream().map(entry -> entry.signedAmount().minorUnits()).reduce(0L, Long::sum))
                .as("the journal must always balance to zero for a transfer")
                .isZero();
    }

    @Test
    @DisplayName("an overdraft is refused and nothing is persisted")
    void overdraftRefused() {
        service.deposit(new DepositCommand(wallet.id(), 10_000, "key-deposit-3", null));

        assertThatExceptionOfType(InsufficientFundsException.class)
                .isThrownBy(() -> service.withdraw(new WithdrawalCommand(wallet.id(), 10_001, "key-withdraw-1", null)));

        assertThat(accounts.findById(TENANT, wallet.id()).orElseThrow().balance()).isEqualTo(Money.ofMinor(10_000, NGN));
        assertThat(transactions.count()).isEqualTo(1);
        assertThat(outbox.events()).hasSize(1);
    }

    @Test
    @DisplayName("a frozen account can receive money but cannot send it")
    void frozenAccountSemantics() {
        accountStatus(wallet.id(), AccountStatus.FROZEN);

        service.deposit(new DepositCommand(wallet.id(), 5_000, "key-deposit-4", null));
        assertThatExceptionOfType(AccountNotActiveException.class)
                .isThrownBy(() -> service.withdraw(new WithdrawalCommand(wallet.id(), 1_000, "key-withdraw-2", null)));
    }

    @Test
    @DisplayName("the receipt reports the balance on the side the money actually landed")
    void receiptReportsTheCorrectSide() {
        MoneyMovementResult deposit = service.deposit(new DepositCommand(wallet.id(), 30_000, "key-receipt-1", null));
        assertThat(deposit.sourceBalanceAfter()).as("a deposit has no debit side").isNull();
        assertThat(deposit.targetBalanceAfter()).isEqualTo(Money.ofMinor(30_000, NGN));

        MoneyMovementResult withdrawal =
                service.withdraw(new WithdrawalCommand(wallet.id(), 10_000, "key-receipt-2", null));
        assertThat(withdrawal.sourceBalanceAfter()).isEqualTo(Money.ofMinor(20_000, NGN));
        assertThat(withdrawal.targetBalanceAfter()).as("a withdrawal has no credit side").isNull();
    }

    @Test
    @DisplayName("a retried request returns the original result instead of moving money twice")
    void replayIsIdempotent() {
        DepositCommand command = new DepositCommand(wallet.id(), 20_000, "key-deposit-5", "salary");

        MoneyMovementResult first = service.deposit(command);
        MoneyMovementResult second = service.deposit(command);

        assertThat(second.transactionId()).isEqualTo(first.transactionId());
        assertThat(second.replayed()).isTrue();
        assertThat(accounts.findById(TENANT, wallet.id()).orElseThrow().balance())
                .as("the balance must only move once")
                .isEqualTo(Money.ofMinor(20_000, NGN));
        assertThat(transactions.count()).isEqualTo(1);
        assertThat(outbox.events()).hasSize(1);
    }

    @Test
    @DisplayName("re-using a key for a different intent is an error, not a replay")
    void keyReuseWithDifferentIntentFails() {
        service.deposit(new DepositCommand(wallet.id(), 20_000, "key-deposit-6", "salary"));

        assertThatExceptionOfType(IdempotencyKeyReuseException.class)
                .isThrownBy(() -> service.deposit(new DepositCommand(wallet.id(), 90_000, "key-deposit-6", "salary")));
    }

    @Test
    @DisplayName("another tenant cannot reach the account")
    void tenantIsolation() {
        FundsApplicationService otherTenant = new FundsApplicationService(accounts, transactions, outbox,
                new FixedPrincipalProvider("tenant-b"), Clock.fixed(NOW, ZoneOffset.UTC), new SimpleMeterRegistry());

        assertThatExceptionOfType(ResourceNotFoundException.class)
                .isThrownBy(() -> otherTenant.deposit(new DepositCommand(wallet.id(), 1_000, "key-deposit-7", null)));
    }

    private void accountStatus(AccountId accountId, AccountStatus status) {
        Account account = accounts.findById(TENANT, accountId).orElseThrow();
        account.changeStatus(status, NOW);
        accounts.save(account);
    }
}
