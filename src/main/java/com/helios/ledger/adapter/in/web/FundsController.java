package com.helios.ledger.adapter.in.web;

import com.helios.ledger.adapter.in.web.dto.MoneyMovementRequest;
import com.helios.ledger.adapter.in.web.dto.MovementResponse;
import com.helios.ledger.adapter.in.web.dto.TransferRequest;
import com.helios.ledger.application.model.MoneyMovementResult;
import com.helios.ledger.application.port.in.DepositCommand;
import com.helios.ledger.application.port.in.FundsUseCase;
import com.helios.ledger.application.port.in.TransferCommand;
import com.helios.ledger.application.port.in.WithdrawalCommand;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.UUID;

/**
 * Inbound HTTP adapter for money movement.
 *
 * <p>{@code Idempotency-Key} is mandatory on every operation that moves money — retries are
 * inevitable (timeouts, flaky networks, impatient users) and a duplicate debit is not acceptable.
 * Replays are signalled to the caller with {@code Idempotency-Replayed: true}.
 */
@RestController
@RequestMapping("/api/v1")
@Validated
class FundsController {

    static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";
    private static final String REPLAYED_HEADER = "Idempotency-Replayed";

    private final FundsUseCase fundsUseCase;

    FundsController(FundsUseCase fundsUseCase) {
        this.fundsUseCase = fundsUseCase;
    }

    @PostMapping("/accounts/{accountId}/deposits")
    @PreAuthorize("hasAuthority('SCOPE_ledger:write')")
    ResponseEntity<MovementResponse> deposit(@PathVariable UUID accountId,
                                             @RequestHeader(IDEMPOTENCY_KEY_HEADER)
                                             @Size(min = 8, max = 128) String idempotencyKey,
                                             @Valid @RequestBody MoneyMovementRequest request) {
        MoneyMovementResult result = fundsUseCase.deposit(
                new DepositCommand(WebMapper.toAccountId(accountId), request.amountMinor(), idempotencyKey,
                        request.description()));
        return movementResponse(result);
    }

    @PostMapping("/accounts/{accountId}/withdrawals")
    @PreAuthorize("hasAuthority('SCOPE_ledger:write')")
    ResponseEntity<MovementResponse> withdraw(@PathVariable UUID accountId,
                                              @RequestHeader(IDEMPOTENCY_KEY_HEADER)
                                              @Size(min = 8, max = 128) String idempotencyKey,
                                              @Valid @RequestBody MoneyMovementRequest request) {
        MoneyMovementResult result = fundsUseCase.withdraw(
                new WithdrawalCommand(WebMapper.toAccountId(accountId), request.amountMinor(), idempotencyKey,
                        request.description()));
        return movementResponse(result);
    }

    @PostMapping("/transfers")
    @PreAuthorize("hasAuthority('SCOPE_ledger:write')")
    ResponseEntity<MovementResponse> transfer(@RequestHeader(IDEMPOTENCY_KEY_HEADER)
                                              @Size(min = 8, max = 128) String idempotencyKey,
                                              @Valid @RequestBody TransferRequest request) {
        MoneyMovementResult result = fundsUseCase.transfer(new TransferCommand(
                WebMapper.toAccountId(request.sourceAccountId()),
                WebMapper.toAccountId(request.targetAccountId()),
                request.amountMinor(),
                idempotencyKey,
                request.description()));
        return movementResponse(result);
    }

    private ResponseEntity<MovementResponse> movementResponse(MoneyMovementResult result) {
        return ResponseEntity
                .created(URI.create("/api/v1/transactions/" + result.transactionId()))
                .header(REPLAYED_HEADER, Boolean.toString(result.replayed()))
                .body(WebMapper.toResponse(result));
    }
}
