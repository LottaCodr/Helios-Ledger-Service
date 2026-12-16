package com.helios.ledger.domain.model;

import java.util.Objects;
import java.util.UUID;

public record EntryId(UUID value) {

    public EntryId {
        Objects.requireNonNull(value, "value is required");
    }

    public static EntryId random() {
        return new EntryId(UUID.randomUUID());
    }

    public static EntryId of(UUID value) {
        return new EntryId(value);
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
