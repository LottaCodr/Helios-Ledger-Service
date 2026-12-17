package com.helios.ledger.adapter.out.persistence;

import com.helios.ledger.domain.model.EntryDirection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

interface LedgerEntryJpaRepository extends JpaRepository<LedgerEntryEntity, UUID> {

    Page<LedgerEntryEntity> findByTenantIdAndAccountIdAndOccurredAtBetween(
            String tenantId, UUID accountId, Instant from, Instant to, Pageable pageable);

    List<LedgerEntryEntity> findByTenantIdAndTransactionId(String tenantId, UUID transactionId);

    @Query("""
            select e.direction as direction,
                   coalesce(sum(e.amountMinor), 0) as totalMinor,
                   count(e) as entryCount
              from LedgerEntryEntity e
             where e.tenantId = :tenantId and e.accountId = :accountId
             group by e.direction
            """)
    List<DirectionTotal> totalsFor(@Param("tenantId") String tenantId, @Param("accountId") UUID accountId);

    /** Projection: the database does the aggregation, the application just reads it. */
    interface DirectionTotal {
        EntryDirection getDirection();

        Long getTotalMinor();

        Long getEntryCount();
    }
}
