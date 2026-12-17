package com.helios.ledger.application.exception;

/** The caller is authenticated but its token does not carry a tenant, so it may not touch the ledger. */
public class MissingTenantClaimException extends RuntimeException {

    public MissingTenantClaimException(String claimName) {
        super("Access token is missing the required '%s' claim".formatted(claimName));
    }
}
