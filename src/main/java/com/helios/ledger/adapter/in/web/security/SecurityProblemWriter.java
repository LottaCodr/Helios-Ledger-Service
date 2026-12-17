package com.helios.ledger.adapter.in.web.security;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;

/** Shared serialisation for the errors raised inside the security filter chain. */
final class SecurityProblemWriter {

    private SecurityProblemWriter() {
    }

    static void write(ObjectMapper objectMapper, HttpServletResponse response, HttpStatus status,
                      ProblemDetail detail) throws IOException {
        response.setStatus(status.value());
        response.setContentType("application/problem+json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(detail));
    }
}
