package com.helios.ledger.application.port.in;

import com.helios.ledger.domain.model.AccountId;

public record TransferCommand(AccountId sourceAccountId,
                              AccountId targetAccountId,
                              long amountMinor,
                              String idempotencyKey,
                              String description) {
}
