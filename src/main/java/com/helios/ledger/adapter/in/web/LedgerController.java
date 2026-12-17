package com.helios.ledger.adapter.in.web;

import com.helios.ledger.adapter.in.web.dto.EntryResponse;
import com.helios.ledger.adapter.in.web.dto.PageResponse;
import com.helios.ledger.adapter.in.web.dto.TransactionResponse;
import com.helios.ledger.application.port.in.LedgerQueryUseCase;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.UUID;

/** Read side: the journal is queryable per account and per transaction. */
@RestController
@RequestMapping("/api/v1")
@Validated
class LedgerController {

    private final LedgerQueryUseCase ledgerQueryUseCase;

    LedgerController(LedgerQueryUseCase ledgerQueryUseCase) {
        this.ledgerQueryUseCase = ledgerQueryUseCase;
    }

    @GetMapping("/accounts/{accountId}/entries")
    @PreAuthorize("hasAuthority('SCOPE_ledger:read')")
    PageResponse<EntryResponse> entries(
            @PathVariable UUID accountId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return WebMapper.toPageResponse(
                ledgerQueryUseCase.entries(WebMapper.toAccountId(accountId), from, to, page, size),
                WebMapper::toResponse);
    }

    @GetMapping("/transactions/{transactionId}")
    @PreAuthorize("hasAuthority('SCOPE_ledger:read')")
    TransactionResponse transaction(@PathVariable UUID transactionId) {
        return WebMapper.toResponse(ledgerQueryUseCase.transaction(WebMapper.toTransactionId(transactionId)));
    }
}
