package com.helios.ledger.domain.exception;

public class InvalidAmountException extends DomainException {

    public InvalidAmountException(String reason) {
        super(DomainErrorCode.INVALID_AMOUNT, "Invalid amount: " + reason);
    }
}
