package com.helios.ledger.domain.exception;

import java.util.Objects;

/** Base type for every rule violation raised by the domain model. */
public abstract class DomainException extends RuntimeException {

    private final DomainErrorCode code;

    protected DomainException(DomainErrorCode code, String message) {
        super(message);
        this.code = Objects.requireNonNull(code, "code is required");
    }

    public DomainErrorCode code() {
        return code;
    }
}
