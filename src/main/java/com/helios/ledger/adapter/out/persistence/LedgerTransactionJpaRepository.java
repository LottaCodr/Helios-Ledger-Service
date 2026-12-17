package com.helios.ledger.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

interface LedgerTransactionJpaRepository extends JpaRepository<LedgerTransactionEntity, UUID> {

    Optional<LedgerTransactionEntity> findByTenantIdAndIdempotencyKey(String tenantId, String idempotencyKey);

    Optional<LedgerTransactionEntity> findByIdAndTenantId(UUID id, String tenantId);
}
