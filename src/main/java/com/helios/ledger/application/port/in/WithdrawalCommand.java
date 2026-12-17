package com.helios.ledger.application.port.in;

import com.helios.ledger.domain.model.AccountId;

public record WithdrawalCommand(AccountId accountId, long amountMinor, String idempotencyKey, String description) {
}
