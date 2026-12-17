package com.helios.ledger.application.service;

import com.helios.ledger.application.exception.ResourceNotFoundException;
import com.helios.ledger.application.model.PageResult;
import com.helios.ledger.application.port.in.LedgerQueryUseCase;
import com.helios.ledger.application.port.out.AccountRepository;
import com.helios.ledger.application.port.out.LedgerEntryRepository;
import com.helios.ledger.application.port.out.LedgerTransactionRepository;
import com.helios.ledger.application.port.out.PrincipalProvider;
import com.helios.ledger.domain.model.AccountId;
import com.helios.ledger.domain.model.LedgerEntry;
import com.helios.ledger.domain.model.LedgerTransaction;
import com.helios.ledger.domain.model.TransactionId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
@Transactional(readOnly = true)
public class LedgerQueryApplicationService implements LedgerQueryUseCase {

    private final LedgerEntryRepository entries;
    private final LedgerTransactionRepository transactions;
    private final AccountRepository accounts;
    private final PrincipalProvider principalProvider;

    public LedgerQueryApplicationService(LedgerEntryRepository entries,
                                         LedgerTransactionRepository transactions,
                                         AccountRepository accounts,
                                         PrincipalProvider principalProvider) {
        this.entries = entries;
        this.transactions = transactions;
        this.accounts = accounts;
        this.principalProvider = principalProvider;
    }

    @Override
    public PageResult<LedgerEntry> entries(AccountId accountId, Instant from, Instant to, int page, int size) {
        String tenantId = principalProvider.current().tenantId();
        // Existence check first: an empty page must not be indistinguishable from a wrong tenant.
        accounts.findById(tenantId, accountId)
                .orElseThrow(() -> new ResourceNotFoundException("account", accountId.toString()));
        return entries.findByAccount(tenantId, accountId, from, to, page, size);
    }

    @Override
    public LedgerTransaction transaction(TransactionId transactionId) {
        String tenantId = principalProvider.current().tenantId();
        return transactions.findById(tenantId, transactionId)
                .orElseThrow(() -> new ResourceNotFoundException("transaction", transactionId.toString()));
    }
}
