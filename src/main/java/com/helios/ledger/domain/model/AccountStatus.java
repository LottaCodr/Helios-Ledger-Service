package com.helios.ledger.domain.model;

/**
 * Account lifecycle.
 *
 * <ul>
 *   <li>{@code ACTIVE}   – money may move in and out.</li>
 *   <li>{@code FROZEN}   – money may still arrive, but nothing may leave (compliance hold).</li>
 *   <li>{@code CLOSED}   – terminal: no movement at all, and the balance must already be zero.</li>
 * </ul>
 */
public enum AccountStatus {
    ACTIVE,
    FROZEN,
    CLOSED;

    public boolean blocksDebits() {
        return this != ACTIVE;
    }

    public boolean blocksCredits() {
        return this == CLOSED;
    }

    public boolean isTerminal() {
        return this == CLOSED;
    }
}
