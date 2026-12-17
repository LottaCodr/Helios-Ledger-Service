package com.helios.ledger.adapter.in.web;

import com.helios.ledger.adapter.in.web.dto.AccountResponse;
import com.helios.ledger.adapter.in.web.dto.ChangeStatusRequest;
import com.helios.ledger.adapter.in.web.dto.OpenAccountRequest;
import com.helios.ledger.adapter.in.web.dto.PageResponse;
import com.helios.ledger.adapter.in.web.dto.ReconciliationResponse;
import com.helios.ledger.application.port.in.AccountUseCase;
import com.helios.ledger.application.port.in.OpenAccountCommand;
import com.helios.ledger.domain.model.Account;
import com.helios.ledger.domain.model.AccountStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.Currency;
import java.util.UUID;

/**
 * Inbound HTTP adapter for accounts. It translates HTTP into use-case calls and back — no business
 * rules, no persistence, no annotations from the domain leaking into the wire format.
 */
@RestController
@RequestMapping("/api/v1/accounts")
@Validated
class AccountController {

    private final AccountUseCase accountUseCase;

    AccountController(AccountUseCase accountUseCase) {
        this.accountUseCase = accountUseCase;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('SCOPE_ledger:write')")
    ResponseEntity<AccountResponse> open(@Valid @RequestBody OpenAccountRequest request) {
        Account account = accountUseCase.open(
                new OpenAccountCommand(request.ownerReference(), Currency.getInstance(request.currency())));
        return ResponseEntity.created(URI.create("/api/v1/accounts/" + account.id()))
                .body(WebMapper.toResponse(account));
    }

    @GetMapping("/{accountId}")
    @PreAuthorize("hasAuthority('SCOPE_ledger:read')")
    AccountResponse get(@PathVariable UUID accountId) {
        return WebMapper.toResponse(accountUseCase.get(WebMapper.toAccountId(accountId)));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('SCOPE_ledger:read')")
    PageResponse<AccountResponse> list(@RequestParam(required = false) AccountStatus status,
                                       @RequestParam(defaultValue = "0") @Min(0) int page,
                                       @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return WebMapper.toPageResponse(accountUseCase.list(status, page, size), WebMapper::toResponse);
    }

    @PatchMapping("/{accountId}/status")
    @PreAuthorize("hasAuthority('SCOPE_ledger:admin')")
    AccountResponse changeStatus(@PathVariable UUID accountId, @Valid @RequestBody ChangeStatusRequest request) {
        return WebMapper.toResponse(
                accountUseCase.changeStatus(WebMapper.toAccountId(accountId), request.status()));
    }

    @GetMapping("/{accountId}/reconciliation")
    @PreAuthorize("hasAuthority('SCOPE_ledger:read')")
    ReconciliationResponse reconcile(@PathVariable UUID accountId) {
        return WebMapper.toResponse(accountUseCase.reconcile(WebMapper.toAccountId(accountId)));
    }
}
