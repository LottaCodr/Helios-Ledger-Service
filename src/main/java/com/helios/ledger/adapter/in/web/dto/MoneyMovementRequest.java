package com.helios.ledger.adapter.in.web.dto;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Body of a deposit or a withdrawal. Amounts are always in minor units of the account currency. */
public record MoneyMovementRequest(
        @Positive(message = "must be greater than zero") long amountMinor,
        @Size(max = 255) String description) {
}
