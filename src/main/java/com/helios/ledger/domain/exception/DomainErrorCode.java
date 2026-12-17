package com.helios.ledger.domain.exception;

/**
 * Stable, machine-readable error codes. Clients branch on these, never on the message text.
 * The values are part of the public API contract and may only be added to, never renamed.
 */
public enum DomainErrorCode {
    INVALID_AMOUNT,
    INSUFFICIENT_FUNDS,
    ACCOUNT_NOT_ACTIVE,
    ACCOUNT_TERMINAL_STATE,
    ACCOUNT_BALANCE_NOT_ZERO,
    CURRENCY_MISMATCH,
    SAME_ACCOUNT_TRANSFER
}
