package com.helios.ledger.application.exception;

/**
 * A request with the same idempotency key is being processed right now. The caller should retry
 * and will then receive the replayed result.
 */
public class ConcurrentRequestException extends RuntimeException {

    public ConcurrentRequestException(String idempotencyKey) {
        super("A request with Idempotency-Key '%s' is currently in progress; retry shortly".formatted(idempotencyKey));
    }
}
