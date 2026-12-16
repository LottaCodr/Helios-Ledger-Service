package com.helios.ledger.application.model;

/** Aggregated journal activity for one account, in minor units. */
public record EntryTotals(long debitMinor, long creditMinor, long entryCount) {

    public static EntryTotals empty() {
        return new EntryTotals(0L, 0L, 0L);
    }

    /** Credits minus debits: what the account balance must equal if the journal is intact. */
    public long netMinor() {
        return creditMinor - debitMinor;
    }
}
