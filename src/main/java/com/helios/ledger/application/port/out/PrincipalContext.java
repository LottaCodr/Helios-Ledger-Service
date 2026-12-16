package com.helios.ledger.application.port.out;

/**
 * The authenticated caller as the application sees it.
 *
 * @param tenantId the tenant the caller may act for — every query is scoped by it
 * @param subject  the caller's identity, used for audit trails
 */
public record PrincipalContext(String tenantId, String subject) {

    public PrincipalContext {
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("tenantId must not be blank");
        }
    }
}
