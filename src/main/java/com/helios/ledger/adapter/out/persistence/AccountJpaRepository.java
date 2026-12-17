package com.helios.ledger.adapter.out.persistence;

import com.helios.ledger.domain.model.AccountStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

interface AccountJpaRepository extends JpaRepository<AccountEntity, UUID> {

    Optional<AccountEntity> findByIdAndTenantId(UUID id, String tenantId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from AccountEntity a where a.id = :id and a.tenantId = :tenantId")
    Optional<AccountEntity> findForUpdate(@Param("id") UUID id, @Param("tenantId") String tenantId);

    Page<AccountEntity> findByTenantId(String tenantId, Pageable pageable);

    Page<AccountEntity> findByTenantIdAndStatus(String tenantId, AccountStatus status, Pageable pageable);
}
