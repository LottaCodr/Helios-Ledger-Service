package com.helios.ledger.domain.exception;

public class AccountNotActiveException extends DomainException {

    public AccountNotActiveException(String accountId, String status) {
        super(DomainErrorCode.ACCOUNT_NOT_ACTIVE,
                "Account %s is %s and does not accept this movement".formatted(accountId, status));
    }
}
