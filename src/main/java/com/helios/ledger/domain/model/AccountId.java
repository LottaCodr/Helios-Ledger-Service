package com.helios.ledger.domain.model;

import java.util.Objects;
import java.util.UUID;

/** Typed identifier: prevents an account id being passed where a transaction id is expected. */
public record AccountId(UUID value) implements Comparable<AccountId> {

    public AccountId {
        Objects.requireNonNull(value, "value is required");
    }

    public static AccountId of(UUID value) {
        return new AccountId(value);
    }

    public static AccountId random() {
        return new AccountId(UUID.randomUUID());
    }

    @Override
    public int compareTo(AccountId other) {
        return value.compareTo(other.value);
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
