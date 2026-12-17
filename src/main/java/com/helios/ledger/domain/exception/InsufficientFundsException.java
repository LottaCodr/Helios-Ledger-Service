package com.helios.ledger.domain.exception;

public class InsufficientFundsException extends DomainException {

    public InsufficientFundsException(String accountId, String available, String requested) {
        super(DomainErrorCode.INSUFFICIENT_FUNDS,
                "Account %s holds %s but %s was requested".formatted(accountId, available, requested));
    }
}
