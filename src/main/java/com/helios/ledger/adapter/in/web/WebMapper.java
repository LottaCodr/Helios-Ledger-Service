package com.helios.ledger.adapter.in.web;

import com.helios.ledger.adapter.in.web.dto.AccountResponse;
import com.helios.ledger.adapter.in.web.dto.EntryResponse;
import com.helios.ledger.adapter.in.web.dto.MoneyDto;
import com.helios.ledger.adapter.in.web.dto.MovementResponse;
import com.helios.ledger.adapter.in.web.dto.PageResponse;
import com.helios.ledger.adapter.in.web.dto.ReconciliationResponse;
import com.helios.ledger.adapter.in.web.dto.TransactionResponse;
import com.helios.ledger.application.model.MoneyMovementResult;
import com.helios.ledger.application.model.PageResult;
import com.helios.ledger.application.model.ReconciliationReport;
import com.helios.ledger.domain.model.Account;
import com.helios.ledger.domain.model.AccountId;
import com.helios.ledger.domain.model.LedgerEntry;
import com.helios.ledger.domain.model.LedgerTransaction;
import com.helios.ledger.domain.model.Money;
import com.helios.ledger.domain.model.TransactionId;

import java.util.List;
import java.util.function.Function;

/** Domain → wire mapping. Hand-written: explicit, debuggable and free of reflection magic. */
final class WebMapper {

    private WebMapper() {
    }

    static MoneyDto toDto(Money money) {
        return money == null ? null : new MoneyDto(money.minorUnits(), money.currency().getCurrencyCode());
    }

    static AccountResponse toResponse(Account account) {
        return new AccountResponse(
                account.id().toString(),
                account.ownerReference(),
                account.currency().getCurrencyCode(),
                account.balance().minorUnits(),
                account.status().name(),
                account.createdAt(),
                account.updatedAt(),
                account.version());
    }

    static MovementResponse toResponse(MoneyMovementResult result) {
        return new MovementResponse(
                result.transactionId().toString(),
                result.type().name(),
                idOf(result.sourceAccountId()),
                idOf(result.targetAccountId()),
                toDto(result.amount()),
                result.description(),
                result.occurredAt(),
                result.replayed(),
                toDto(result.sourceBalanceAfter()),
                toDto(result.targetBalanceAfter()));
    }

    static EntryResponse toResponse(LedgerEntry entry) {
        return new EntryResponse(
                entry.id().toString(),
                entry.transactionId().toString(),
                entry.accountId().toString(),
                entry.direction().name(),
                toDto(entry.amount()),
                entry.occurredAt());
    }

    static TransactionResponse toResponse(LedgerTransaction transaction) {
        return new TransactionResponse(
                transaction.id().toString(),
                transaction.type().name(),
                idOf(transaction.sourceAccountId()),
                idOf(transaction.targetAccountId()),
                toDto(transaction.amount()),
                transaction.description(),
                transaction.idempotencyKey(),
                transaction.occurredAt(),
                transaction.entries().stream().map(WebMapper::toResponse).toList());
    }

    static ReconciliationResponse toResponse(ReconciliationReport report) {
        return new ReconciliationResponse(
                report.accountId().toString(),
                toDto(report.storedBalance()),
                toDto(report.ledgerBalance()),
                report.entryCount(),
                report.balanced(),
                report.checkedAt());
    }

    static <D, R> PageResponse<R> toPageResponse(PageResult<D> page, Function<D, R> mapper) {
        List<R> items = page.items().stream().map(mapper).toList();
        return new PageResponse<>(items, page.page(), page.size(), page.totalElements(),
                page.totalPages(), page.hasNext());
    }

    static AccountId toAccountId(java.util.UUID value) {
        return AccountId.of(value);
    }

    static TransactionId toTransactionId(java.util.UUID value) {
        return TransactionId.of(value);
    }

    private static String idOf(AccountId id) {
        return id == null ? null : id.toString();
    }
}
