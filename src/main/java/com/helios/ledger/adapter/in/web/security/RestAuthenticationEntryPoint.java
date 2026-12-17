package com.helios.ledger.adapter.in.web.security;

import com.helios.ledger.adapter.in.web.error.CorrelationIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;

/** 401 responses use the same problem+json contract as everything else. */
@Component
class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;

    RestAuthenticationEntryPoint(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED,
                "A valid bearer token is required to access this resource");
        detail.setTitle("Unauthorized");
        detail.setType(java.net.URI.create("https://api.helios.example/problems/unauthenticated"));
        detail.setProperty("code", "UNAUTHENTICATED");
        String correlationId = MDC.get(CorrelationIdFilter.MDC_KEY);
        if (correlationId != null) {
            detail.setProperty("traceId", correlationId);
        }
        SecurityProblemWriter.write(objectMapper, response, HttpStatus.UNAUTHORIZED, detail);
    }
}
