package com.helios.ledger.adapter.in.web.security;

import com.helios.ledger.adapter.in.web.error.CorrelationIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;

/** 403 responses use the same problem+json contract as everything else. */
@Component
class RestAccessDeniedHandler implements AccessDeniedHandler {

    private final ObjectMapper objectMapper;

    RestAccessDeniedHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN,
                "The caller is not allowed to perform this action");
        detail.setTitle("Forbidden");
        detail.setType(java.net.URI.create("https://api.helios.example/problems/access-denied"));
        detail.setProperty("code", "ACCESS_DENIED");
        String correlationId = MDC.get(CorrelationIdFilter.MDC_KEY);
        if (correlationId != null) {
            detail.setProperty("traceId", correlationId);
        }
        SecurityProblemWriter.write(objectMapper, response, HttpStatus.FORBIDDEN, detail);
    }
}
