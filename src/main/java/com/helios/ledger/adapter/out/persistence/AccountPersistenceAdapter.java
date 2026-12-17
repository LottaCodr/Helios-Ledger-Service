package com.helios.ledger.adapter.out.persistence;

import com.helios.ledger.application.model.PageResult;
import com.helios.ledger.application.port.out.AccountRepository;
import com.helios.ledger.domain.model.Account;
import com.helios.ledger.domain.model.AccountId;
import com.helios.ledger.domain.model.AccountStatus;
import com.helios.ledger.domain.model.Money;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import java.util.Currency;
import java.util.Optional;

@Component
class AccountPersistenceAdapter implements AccountRepository {

    private final AccountJpaRepository repository;

    AccountPersistenceAdapter(AccountJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Account save(Account account) {
        AccountEntity entity = repository.findByIdAndTenantId(account.id().value(), account.tenantId())
                .map(existing -> {
                    existing.applyState(account);
                    return existing;
                })
                .orElseGet(() -> AccountEntity.newFrom(account));
        return toDomain(repository.save(entity));
    }

    @Override
    public Optional<Account> findById(String tenantId, AccountId accountId) {
        return repository.findByIdAndTenantId(accountId.value(), tenantId).map(AccountPersistenceAdapter::toDomain);
    }

    @Override
    public Optional<Account> findByIdForUpdate(String tenantId, AccountId accountId) {
        return repository.findForUpdate(accountId.value(), tenantId).map(AccountPersistenceAdapter::toDomain);
    }

    @Override
    public PageResult<Account> search(String tenantId, AccountStatus status, int page, int size) {
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id")));
        Page<AccountEntity> result = status == null
                ? repository.findByTenantId(tenantId, pageRequest)
                : repository.findByTenantIdAndStatus(tenantId, status, pageRequest);
        return PageResult.of(result.getContent().stream().map(AccountPersistenceAdapter::toDomain).toList(),
                page, size, result.getTotalElements());
    }

    private static Account toDomain(AccountEntity entity) {
        return Account.rehydrate(
                AccountId.of(entity.getId()),
                entity.getTenantId(),
                entity.getOwnerReference(),
                Currency.getInstance(entity.getCurrency()),
                Money.ofMinor(entity.getBalanceMinor(), Currency.getInstance(entity.getCurrency())),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getVersion());
    }
}
