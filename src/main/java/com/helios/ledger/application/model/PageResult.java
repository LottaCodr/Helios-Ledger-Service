package com.helios.ledger.application.model;

import java.util.List;

/**
 * Transport-neutral page of results.
 *
 * <p>Deliberately not Spring Data's {@code Page}: exposing a framework type from a use case would
 * leak pagination internals (and Jackson serialisation surprises) into the public API contract.
 */
public record PageResult<T>(List<T> items, int page, int size, long totalElements) {

    public PageResult {
        items = List.copyOf(items);
        if (page < 0) {
            throw new IllegalArgumentException("page must not be negative");
        }
        if (size < 1) {
            throw new IllegalArgumentException("size must be at least 1");
        }
        if (totalElements < 0) {
            throw new IllegalArgumentException("totalElements must not be negative");
        }
    }

    public static <T> PageResult<T> of(List<T> items, int page, int size, long totalElements) {
        return new PageResult<>(items, page, size, totalElements);
    }

    public static <T> PageResult<T> empty(int page, int size) {
        return new PageResult<>(List.of(), page, size, 0L);
    }

    public int totalPages() {
        return (int) ((totalElements + size - 1) / size);
    }

    public boolean hasNext() {
        return (long) (page + 1) * size < totalElements;
    }
}
