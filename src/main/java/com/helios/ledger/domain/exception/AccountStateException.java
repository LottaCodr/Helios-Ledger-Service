package com.helios.ledger.domain.exception;

/** Raised for illegal lifecycle transitions, e.g. reopening a closed account. */
public class AccountStateException extends DomainException {

    private AccountStateException(DomainErrorCode code, String message) {
        super(code, message);
    }

    public static AccountStateException terminal(String accountId, String status) {
        return new AccountStateException(DomainErrorCode.ACCOUNT_TERMINAL_STATE,
                "Account %s is %s and can no longer change state".formatted(accountId, status));
    }

    public static AccountStateException balanceNotZero(String accountId, String balance) {
        return new AccountStateException(DomainErrorCode.ACCOUNT_BALANCE_NOT_ZERO,
                "Account %s cannot be closed while it holds %s".formatted(accountId, balance));
    }
}
