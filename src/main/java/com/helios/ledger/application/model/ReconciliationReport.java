package com.helios.ledger.application.model;

import com.helios.ledger.domain.model.AccountId;
import com.helios.ledger.domain.model.Money;

import java.time.Instant;

/**
 * Result of comparing the balance stored on the account with the balance the journal implies.
 * This is the cheapest possible control that catches a whole class of ledger bugs.
 */
public record ReconciliationReport(AccountId accountId,
                                   Money storedBalance,
                                   Money ledgerBalance,
                                   long entryCount,
                                   boolean balanced,
                                   Instant checkedAt) {
}
