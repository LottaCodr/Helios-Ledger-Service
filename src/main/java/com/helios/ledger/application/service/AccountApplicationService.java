package com.helios.ledger.application.service;

import com.helios.ledger.application.exception.ResourceNotFoundException;
import com.helios.ledger.application.model.PageResult;
import com.helios.ledger.application.model.EntryTotals;
import com.helios.ledger.application.model.ReconciliationReport;
import com.helios.ledger.application.port.in.AccountUseCase;
import com.helios.ledger.application.port.in.OpenAccountCommand;
import com.helios.ledger.application.port.out.AccountRepository;
import com.helios.ledger.application.port.out.LedgerEntryRepository;
import com.helios.ledger.application.port.out.PrincipalProvider;
import com.helios.ledger.domain.model.Account;
import com.helios.ledger.domain.model.AccountId;
import com.helios.ledger.domain.model.AccountStatus;
import com.helios.ledger.domain.model.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

import java.time.Clock;

@Service
@Transactional(readOnly = true)
public class AccountApplicationService implements AccountUseCase {

    private final AccountRepository accounts;
    private final LedgerEntryRepository entries;
    private final PrincipalProvider principalProvider;
    private final Clock clock;

    public AccountApplicationService(AccountRepository accounts,
                                     LedgerEntryRepository entries,
                                     PrincipalProvider principalProvider,
                                     Clock clock) {
        this.accounts = accounts;
        this.entries = entries;
        this.principalProvider = principalProvider;
        this.clock = clock;
    }

    @Override
    @Transactional
    public Account open(OpenAccountCommand command) {
        String tenantId = principalProvider.current().tenantId();
        Account account = Account.open(AccountId.random(), tenantId, command.ownerReference(), command.currency(),
                clock.instant());
        return accounts.save(account);
    }

    @Override
    public Account get(AccountId accountId) {
        String tenantId = principalProvider.current().tenantId();
        return accounts.findById(tenantId, accountId)
                .orElseThrow(() -> new ResourceNotFoundException("account", accountId.toString()));
    }

    @Override
    public PageResult<Account> list(AccountStatus status, int page, int size) {
        String tenantId = principalProvider.current().tenantId();
        return accounts.search(tenantId, status, page, size);
    }

    @Override
    @Transactional
    public Account changeStatus(AccountId accountId, AccountStatus targetStatus) {
        String tenantId = principalProvider.current().tenantId();
        Account account = accounts.findByIdForUpdate(tenantId, accountId)
                .orElseThrow(() -> new ResourceNotFoundException("account", accountId.toString()));
        account.changeStatus(targetStatus, clock.instant());
        return accounts.save(account);
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReconciliationReport reconcile(AccountId accountId) {
        String tenantId = principalProvider.current().tenantId();
        Account account = accounts.findById(tenantId, accountId)
                .orElseThrow(() -> new ResourceNotFoundException("account", accountId.toString()));
        EntryTotals totals = entries.totalsFor(tenantId, accountId);
        Money ledgerBalance = Money.ofMinor(totals.netMinor(), account.currency());
        return new ReconciliationReport(account.id(), account.balance(), ledgerBalance, totals.entryCount(),
                account.balance().equals(ledgerBalance), clock.instant());
    }
}
