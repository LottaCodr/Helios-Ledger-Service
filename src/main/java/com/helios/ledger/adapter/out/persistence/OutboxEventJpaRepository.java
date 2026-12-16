package com.helios.ledger.adapter.out.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

interface OutboxEventJpaRepository extends JpaRepository<OutboxEventEntity, UUID> {

    /**
     * Claims a batch of unpublished events. The pessimistic write lock means two application
     * instances can poll concurrently without publishing the same event twice.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from OutboxEventEntity o where o.publishedAt is null order by o.occurredAt asc")
    List<OutboxEventEntity> lockUnpublished(Pageable pageable);
}
