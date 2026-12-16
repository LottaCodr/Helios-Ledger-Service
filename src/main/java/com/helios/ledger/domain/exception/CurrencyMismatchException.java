package com.helios.ledger.domain.exception;

public class CurrencyMismatchException extends DomainException {

    public CurrencyMismatchException(String expected, String actual) {
        super(DomainErrorCode.CURRENCY_MISMATCH,
                "Currency mismatch: expected %s but got %s".formatted(expected, actual));
    }
}
