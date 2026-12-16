package com.helios.ledger.application.port.in;

import com.helios.ledger.application.model.PageResult;
import com.helios.ledger.application.model.ReconciliationReport;
import com.helios.ledger.domain.model.Account;
import com.helios.ledger.domain.model.AccountId;
import com.helios.ledger.domain.model.AccountStatus;

/**
 * Inbound port: what an adapter may ask the application to do with accounts.
 * The HTTP controller depends on this interface, never on the implementation.
 */
public interface AccountUseCase {

    Account open(OpenAccountCommand command);

    Account get(AccountId accountId);

    PageResult<Account> list(AccountStatus status, int page, int size);

    Account changeStatus(AccountId accountId, AccountStatus targetStatus);

    ReconciliationReport reconcile(AccountId accountId);
}
