package com.helios.ledger.support;

import java.net.http.HttpHeaders;

public record ApiResponse(int status, String body, HttpHeaders headers) {

    public tools.jackson.databind.JsonNode json() {
        return ApiClient.parse(body);
    }

    public String header(String name) {
        return headers.firstValue(name).orElse(null);
    }

    public String contentType() {
        return header("content-type");
    }
}
