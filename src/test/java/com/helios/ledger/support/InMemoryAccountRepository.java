package com.helios.ledger.support;

import com.helios.ledger.application.model.PageResult;
import com.helios.ledger.application.port.out.AccountRepository;
import com.helios.ledger.domain.model.Account;
import com.helios.ledger.domain.model.AccountId;
import com.helios.ledger.domain.model.AccountStatus;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Hand-written fake, not a Mockito mock: it keeps real state, so a test can assert on the money
 * that actually moved instead of on which method was called.
 */
public class InMemoryAccountRepository implements AccountRepository {

    private final Map<AccountId, Account> store = new LinkedHashMap<>();

    @Override
    public Account save(Account account) {
        store.put(account.id(), account);
        return account;
    }

    @Override
    public Optional<Account> findById(String tenantId, AccountId accountId) {
        return Optional.ofNullable(store.get(accountId))
                .filter(account -> account.tenantId().equals(tenantId));
    }

    @Override
    public Optional<Account> findByIdForUpdate(String tenantId, AccountId accountId) {
        return findById(tenantId, accountId);
    }

    @Override
    public PageResult<Account> search(String tenantId, AccountStatus status, int page, int size) {
        List<Account> matches = store.values().stream()
                .filter(account -> account.tenantId().equals(tenantId))
                .filter(account -> status == null || account.status() == status)
                .sorted(Comparator.comparing(Account::createdAt).reversed())
                .toList();
        int from = Math.min(page * size, matches.size());
        int to = Math.min(from + size, matches.size());
        return PageResult.of(matches.subList(from, to), page, size, matches.size());
    }

    public void clear() {
        store.clear();
    }
}
