package com.helios.ledger.application.exception;

/**
 * The supplied idempotency key was already used for a *different* movement.
 * Silently replaying the stored response would corrupt the caller's view of the world, so this is
 * an error the caller must see.
 */
public class IdempotencyKeyReuseException extends RuntimeException {

    public IdempotencyKeyReuseException(String idempotencyKey) {
        super("Idempotency-Key '%s' was already used for a different request".formatted(idempotencyKey));
    }
}
