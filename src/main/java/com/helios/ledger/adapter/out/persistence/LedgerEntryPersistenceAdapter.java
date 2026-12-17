package com.helios.ledger.adapter.out.persistence;

import com.helios.ledger.application.model.EntryTotals;
import com.helios.ledger.application.model.PageResult;
import com.helios.ledger.application.port.out.LedgerEntryRepository;
import com.helios.ledger.domain.model.AccountId;
import com.helios.ledger.domain.model.EntryDirection;
import com.helios.ledger.domain.model.LedgerEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
class LedgerEntryPersistenceAdapter implements LedgerEntryRepository {

    /** Open-ended ranges are normalised here so the query stays a plain indexed BETWEEN. */
    private static final Instant BEGINNING_OF_TIME = Instant.EPOCH;
    private static final Instant END_OF_TIME = Instant.parse("9999-12-31T23:59:59Z");

    private final LedgerEntryJpaRepository repository;

    LedgerEntryPersistenceAdapter(LedgerEntryJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public PageResult<LedgerEntry> findByAccount(String tenantId,
                                                 AccountId accountId,
                                                 Instant from,
                                                 Instant to,
                                                 int page,
                                                 int size) {
        PageRequest pageRequest = PageRequest.of(page, size,
                Sort.by(Sort.Direction.DESC, "occurredAt").and(Sort.by(Sort.Direction.DESC, "id")));
        Page<LedgerEntryEntity> result = repository.findByTenantIdAndAccountIdAndOccurredAtBetween(
                tenantId,
                accountId.value(),
                from == null ? BEGINNING_OF_TIME : from,
                to == null ? END_OF_TIME : to,
                pageRequest);
        return PageResult.of(result.getContent().stream().map(LedgerEntryEntity::toDomain).toList(),
                page, size, result.getTotalElements());
    }

    @Override
    public EntryTotals totalsFor(String tenantId, AccountId accountId) {
        long debits = 0L;
        long credits = 0L;
        long count = 0L;
        for (LedgerEntryJpaRepository.DirectionTotal total : repository.totalsFor(tenantId, accountId.value())) {
            long sum = total.getTotalMinor() == null ? 0L : total.getTotalMinor();
            long lines = total.getEntryCount() == null ? 0L : total.getEntryCount();
            count += lines;
            if (total.getDirection() == EntryDirection.DEBIT) {
                debits = sum;
            } else if (total.getDirection() == EntryDirection.CREDIT) {
                credits = sum;
            }
        }
        return new EntryTotals(debits, credits, count);
    }
}
