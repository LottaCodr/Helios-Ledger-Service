package com.helios.ledger.application.port.out;

import com.helios.ledger.application.model.PageResult;
import com.helios.ledger.domain.model.Account;
import com.helios.ledger.domain.model.AccountId;
import com.helios.ledger.domain.model.AccountStatus;

import java.util.Optional;

/**
 * Outbound port for account persistence.
 *
 * <p>{@link #findByIdForUpdate} is a deliberate part of the contract: callers that are about to
 * change a balance must be able to ask for a write lock, and the adapter decides how that is
 * implemented (row lock, advisory lock, ...).
 */
public interface AccountRepository {

    Account save(Account account);

    Optional<Account> findById(String tenantId, AccountId accountId);

    Optional<Account> findByIdForUpdate(String tenantId, AccountId accountId);

    PageResult<Account> search(String tenantId, AccountStatus status, int page, int size);
}
