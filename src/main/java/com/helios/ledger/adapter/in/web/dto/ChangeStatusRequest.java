package com.helios.ledger.adapter.in.web.dto;

import com.helios.ledger.domain.model.AccountStatus;
import jakarta.validation.constraints.NotNull;

public record ChangeStatusRequest(@NotNull AccountStatus status) {
}
