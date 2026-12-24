package com.helios.ledger.application.service;

import com.helios.ledger.application.exception.IdempotencyKeyReuseException;
import com.helios.ledger.application.exception.ResourceNotFoundException;
import com.helios.ledger.application.model.MoneyMovementResult;
import com.helios.ledger.application.model.RequestFingerprint;
import com.helios.ledger.application.port.in.DepositCommand;
import com.helios.ledger.application.port.in.FundsUseCase;
import com.helios.ledger.application.port.in.TransferCommand;
import com.helios.ledger.application.port.in.WithdrawalCommand;
import com.helios.ledger.application.port.out.AccountRepository;
import com.helios.ledger.application.port.out.DomainEvent;
import com.helios.ledger.application.port.out.LedgerTransactionRepository;
import com.helios.ledger.application.port.out.OutboxPort;
import com.helios.ledger.application.port.out.PrincipalProvider;
import com.helios.ledger.domain.model.Account;
import com.helios.ledger.domain.model.AccountId;
import com.helios.ledger.domain.model.LedgerTransaction;
import com.helios.ledger.domain.model.Money;
import com.helios.ledger.domain.exception.SameAccountTransferException;
import com.helios.ledger.domain.model.TransactionType;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;


/**
 * Single write model for money movement.
 *
 * <p>Every operation follows the same shape:
 * <ol>
 *   <li>fingerprint the intent and look for an earlier movement with the same idempotency key,</li>
 *   <li>take write locks on the affected accounts <em>in a deterministic order</em>,</li>
 *   <li>let the aggregate apply the movement (all invariants live in the domain),</li>
 *   <li>append the journal transaction and an outbox event in the same database transaction.</li>
 * </ol>
 * Either all of that commits or none of it does.
 */
@Service
public class FundsApplicationService implements FundsUseCase {

    private static final String METRIC_NAME = "ledger.movements";

    private final AccountRepository accounts;
    private final LedgerTransactionRepository transactions;
    private final OutboxPort outbox;
    private final PrincipalProvider principalProvider;
    private final Clock clock;
    private final MeterRegistry meterRegistry;

    public FundsApplicationService(AccountRepository accounts,
                                   LedgerTransactionRepository transactions,
                                   OutboxPort outbox,
                                   PrincipalProvider principalProvider,
                                   Clock clock,
                                   MeterRegistry meterRegistry) {
        this.accounts = accounts;
        this.transactions = transactions;
        this.outbox = outbox;
        this.principalProvider = principalProvider;
        this.clock = clock;
        this.meterRegistry = meterRegistry;
    }

    @Override
    @Transactional
    public MoneyMovementResult deposit(DepositCommand command) {
        String tenantId = principalProvider.current().tenantId();
        String fingerprint = RequestFingerprint.of(TransactionType.DEPOSIT.name(), command.accountId(),
                command.amountMinor(), command.description());

        var replay = replayIfPresent(tenantId, command.idempotencyKey(), fingerprint);
        if (replay.isPresent()) {
            return replay.get();
        }

        Instant now = clock.instant();
        Account account = lockAccount(tenantId, command.accountId());
        // The first lookup can race a request holding this account lock. Recheck after
        // acquiring it, before applying business rules to an already-committed duplicate.
        replay = replayIfPresent(tenantId, command.idempotencyKey(), fingerprint);
        if (replay.isPresent()) {
            return replay.get();
        }
        Money amount = Money.ofMinor(command.amountMinor(), account.currency());
        account.credit(amount, now);

        LedgerTransaction transaction = LedgerTransaction.deposit(tenantId, account.id(), amount,
                command.idempotencyKey(), fingerprint, command.description(), now);
        // a deposit has no debit side: the account is the credited (target) side
        return commit(transaction, null, account, amount, command.description());
    }

    @Override
    @Transactional
    public MoneyMovementResult withdraw(WithdrawalCommand command) {
        String tenantId = principalProvider.current().tenantId();
        String fingerprint = RequestFingerprint.of(TransactionType.WITHDRAWAL.name(), command.accountId(),
                command.amountMinor(), command.description());

        var replay = replayIfPresent(tenantId, command.idempotencyKey(), fingerprint);
        if (replay.isPresent()) {
            return replay.get();
        }

        Instant now = clock.instant();
        Account account = lockAccount(tenantId, command.accountId());
        // The first lookup can race a request holding this account lock. Recheck after
        // acquiring it, before applying business rules to an already-committed duplicate.
        replay = replayIfPresent(tenantId, command.idempotencyKey(), fingerprint);
        if (replay.isPresent()) {
            return replay.get();
        }
        Money amount = Money.ofMinor(command.amountMinor(), account.currency());
        account.debit(amount, now);

        LedgerTransaction transaction = LedgerTransaction.withdrawal(tenantId, account.id(), amount,
                command.idempotencyKey(), fingerprint, command.description(), now);
        // a withdrawal has no credit side: the account is the debited (source) side
        return commit(transaction, account, null, amount, command.description());
    }

    @Override
    @Transactional
    public MoneyMovementResult transfer(TransferCommand command) {
        String tenantId = principalProvider.current().tenantId();
        String fingerprint = RequestFingerprint.of(TransactionType.TRANSFER.name(), command.sourceAccountId(),
                command.targetAccountId(), command.amountMinor(), command.description());

        var replay = replayIfPresent(tenantId, command.idempotencyKey(), fingerprint);
        if (replay.isPresent()) {
            return replay.get();
        }

        if (command.sourceAccountId().equals(command.targetAccountId())) {
            throw new SameAccountTransferException(command.sourceAccountId().toString());
        }

        Instant now = clock.instant();
        Map<AccountId, Account> locked = lockBoth(tenantId, command.sourceAccountId(), command.targetAccountId());
        replay = replayIfPresent(tenantId, command.idempotencyKey(), fingerprint);
        if (replay.isPresent()) {
            return replay.get();
        }
        Account source = locked.get(command.sourceAccountId());
        Account target = locked.get(command.targetAccountId());

        Money amount = Money.ofMinor(command.amountMinor(), source.currency());
        source.debit(amount, now);
        target.credit(amount, now);

        LedgerTransaction transaction = LedgerTransaction.transfer(tenantId, source.id(), target.id(), amount,
                command.idempotencyKey(), fingerprint, command.description(), now);
        return commit(transaction, source, target, amount, command.description());
    }

    /**
     * Commits both balances, the journal transaction and the outbox event inside the caller's
     * transaction. The caller commits or everything rolls back together.
     */
    private MoneyMovementResult commit(LedgerTransaction transaction,
                                       Account debitSide,
                                       Account creditSide,
                                       Money amount,
                                       String description) {
        if (debitSide != null) {
            accounts.save(debitSide);
        }
        if (creditSide != null) {
            accounts.save(creditSide);
        }
        transactions.save(transaction);
        outbox.append(eventFor(transaction, debitSide, creditSide, amount));
        // Recording before the enclosing transaction commits would count rolled-back writes.
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    meterRegistry.counter(METRIC_NAME, "type", transaction.type().name(),
                            "outcome", "committed").increment();
                }
            });
        }
        return new MoneyMovementResult(transaction.id(), transaction.type(),
                transaction.sourceAccountId(), transaction.targetAccountId(), amount, description,
                transaction.occurredAt(), false,
                debitSide == null ? null : debitSide.balance(),
                creditSide == null ? null : creditSide.balance());
    }

    private DomainEvent eventFor(LedgerTransaction transaction, Account source, Account target, Money amount) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("transactionId", transaction.id().toString());
        payload.put("type", transaction.type().name());
        payload.put("amountMinor", amount.minorUnits());
        payload.put("currency", amount.currency().getCurrencyCode());
        if (source != null) {
            payload.put("sourceAccountId", source.id().toString());
            payload.put("sourceBalanceAfterMinor", source.balance().minorUnits());
        }
        if (target != null) {
            payload.put("targetAccountId", target.id().toString());
            payload.put("targetBalanceAfterMinor", target.balance().minorUnits());
        }
        return new DomainEvent(transaction.tenantId(), "ledger_transaction", transaction.id().value(),
                eventTypeFor(transaction.type()), payload, transaction.occurredAt());
    }

    private String eventTypeFor(TransactionType type) {
        return switch (type) {
            case DEPOSIT -> "money.deposited";
            case WITHDRAWAL -> "money.withdrawn";
            case TRANSFER -> "money.transferred";
        };
    }

    private Optional<MoneyMovementResult> replayIfPresent(String tenantId, String idempotencyKey,
                                                                   String fingerprint) {
        return transactions.findByIdempotencyKey(tenantId, idempotencyKey).map(existing -> {
            if (!existing.matchesFingerprint(fingerprint)) {
                throw new IdempotencyKeyReuseException(idempotencyKey);
            }
            meterRegistry.counter(METRIC_NAME, "type", existing.type().name(), "outcome", "replayed").increment();
            return new MoneyMovementResult(existing.id(), existing.type(), existing.sourceAccountId(),
                    existing.targetAccountId(), existing.amount(), existing.description(), existing.occurredAt(),
                    true, null, null);
        });
    }

    private Account lockAccount(String tenantId, AccountId accountId) {
        return accounts.findByIdForUpdate(tenantId, accountId)
                .orElseThrow(() -> new ResourceNotFoundException("account", accountId.toString()));
    }

    /**
     * Lock acquisition is ordered by account id so that two concurrent transfers between the same
     * pair of accounts can never deadlock: both transactions queue on the same row first.
     */
    private Map<AccountId, Account> lockBoth(String tenantId, AccountId first, AccountId second) {
        List<AccountId> ordered = Stream.of(first, second)
                .sorted(Comparator.comparing(AccountId::value))
                .toList();
        Map<AccountId, Account> locked = new HashMap<>(2);
        for (AccountId accountId : ordered) {
            locked.put(accountId, lockAccount(tenantId, accountId));
        }
        return locked;
    }
}
