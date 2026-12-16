package com.helios.ledger.domain.exception;

public class SameAccountTransferException extends DomainException {

    public SameAccountTransferException(String accountId) {
        super(DomainErrorCode.SAME_ACCOUNT_TRANSFER,
                "Source and target of a transfer must differ, both were %s".formatted(accountId));
    }
}
