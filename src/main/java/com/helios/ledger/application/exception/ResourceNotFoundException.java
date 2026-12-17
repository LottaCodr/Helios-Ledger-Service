package com.helios.ledger.application.exception;

/** Raised when a resource does not exist *for the calling tenant*. Cross-tenant reads also land here. */
public class ResourceNotFoundException extends RuntimeException {

    private final String resource;
    private final String id;

    public ResourceNotFoundException(String resource, String id) {
        super("%s %s was not found".formatted(resource, id));
        this.resource = resource;
        this.id = id;
    }

    public String resource() {
        return resource;
    }

    public String id() {
        return id;
    }
}
