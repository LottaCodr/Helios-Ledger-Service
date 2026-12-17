package com.helios.ledger.adapter.out.persistence;

import com.helios.ledger.domain.model.Account;
import com.helios.ledger.domain.model.AccountStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

/**
 * JPA mapping for the account row.
 *
 * <p>Entities are deliberately kept inside the persistence adapter and never leave it: the domain
 * model owns the rules, the entity owns the table. The {@code @Version} column gives us optimistic
 * concurrency control as a second, cheap line of defence behind the row locks used for movements.
 */
@Entity
@Table(name = "account")
class AccountEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 64, updatable = false)
    private String tenantId;

    @Column(name = "owner_reference", nullable = false, length = 128, updatable = false)
    private String ownerReference;

    @Column(name = "currency", nullable = false, length = 3, updatable = false)
    private String currency;

    @Column(name = "balance_minor", nullable = false)
    private long balanceMinor;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private AccountStatus status;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected AccountEntity() {
        // for JPA
    }

    static AccountEntity newFrom(Account account) {
        AccountEntity entity = new AccountEntity();
        entity.id = account.id().value();
        entity.tenantId = account.tenantId();
        entity.ownerReference = account.ownerReference();
        entity.currency = account.currency().getCurrencyCode();
        entity.balanceMinor = account.balance().minorUnits();
        entity.status = account.status();
        entity.createdAt = account.createdAt();
        entity.updatedAt = account.updatedAt();
        return entity;
    }

    /** Copies the mutable state of the domain object onto the managed entity. */
    void applyState(Account account) {
        this.balanceMinor = account.balance().minorUnits();
        this.status = account.status();
        this.updatedAt = account.updatedAt();
    }

    UUID getId() {
        return id;
    }

    String getTenantId() {
        return tenantId;
    }

    String getOwnerReference() {
        return ownerReference;
    }

    String getCurrency() {
        return currency;
    }

    long getBalanceMinor() {
        return balanceMinor;
    }

    AccountStatus getStatus() {
        return status;
    }

    long getVersion() {
        return version;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    Instant getUpdatedAt() {
        return updatedAt;
    }
}
