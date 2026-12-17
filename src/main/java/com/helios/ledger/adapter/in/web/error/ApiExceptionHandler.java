package com.helios.ledger.adapter.in.web.error;

import com.helios.ledger.application.exception.ConcurrentRequestException;
import com.helios.ledger.application.exception.IdempotencyKeyReuseException;
import com.helios.ledger.application.exception.MissingTenantClaimException;
import com.helios.ledger.application.exception.ResourceNotFoundException;
import com.helios.ledger.domain.exception.DomainErrorCode;
import com.helios.ledger.domain.exception.DomainException;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Single place where every failure becomes an RFC 9457 {@code application/problem+json} response.
 *
 * <p>Two rules make this contract usable by clients: the HTTP status tells the class of problem and
 * the stable {@code code} property tells the exact cause. Messages are for humans and may change;
 * codes may not.
 */
@RestControllerAdvice
class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    private static final String TYPE_BASE = "https://api.helios.example/problems/";

    @ExceptionHandler(DomainException.class)
    ResponseEntity<ProblemDetail> handleDomain(DomainException ex) {
        HttpStatus status = statusFor(ex.code());
        log.debug("Domain rule violated: {} ({})", ex.code(), ex.getMessage());
        return problem(status, ex.code().name(), ex.getMessage());
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    ResponseEntity<ProblemDetail> handleNotFound(ResourceNotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", ex.getMessage());
    }

    @ExceptionHandler(IdempotencyKeyReuseException.class)
    ResponseEntity<ProblemDetail> handleIdempotencyReuse(IdempotencyKeyReuseException ex) {
        return problem(HttpStatus.CONFLICT, "IDEMPOTENCY_KEY_REUSED", ex.getMessage());
    }

    @ExceptionHandler(ConcurrentRequestException.class)
    ResponseEntity<ProblemDetail> handleConcurrent(ConcurrentRequestException ex) {
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.RETRY_AFTER, "1");
        return problem(HttpStatus.CONFLICT, "IDEMPOTENCY_REQUEST_IN_PROGRESS", ex.getMessage(), headers);
    }

    @ExceptionHandler(MissingTenantClaimException.class)
    ResponseEntity<ProblemDetail> handleMissingTenant(MissingTenantClaimException ex) {
        return problem(HttpStatus.FORBIDDEN, "MISSING_TENANT_CLAIM", ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ProblemDetail> handleBodyValidation(MethodArgumentNotValidException ex) {
        List<Map<String, String>> errors = new ArrayList<>();
        ex.getBindingResult().getFieldErrors().forEach(error -> errors.add(Map.of(
                "field", error.getField(),
                "message", error.getDefaultMessage() == null ? "is invalid" : error.getDefaultMessage())));
        ProblemDetail detail = base(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "One or more fields are invalid");
        detail.setProperty("errors", errors);
        return ResponseEntity.badRequest().body(detail);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    ResponseEntity<ProblemDetail> handleParameterValidation(ConstraintViolationException ex) {
        List<Map<String, String>> errors = ex.getConstraintViolations().stream()
                .map(violation -> Map.of(
                        "field", violation.getPropertyPath().toString(),
                        "message", violation.getMessage()))
                .toList();
        ProblemDetail detail = base(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "One or more parameters are invalid");
        detail.setProperty("errors", errors);
        return ResponseEntity.badRequest().body(detail);
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    ResponseEntity<ProblemDetail> handleMissingHeader(MissingRequestHeaderException ex) {
        return problem(HttpStatus.BAD_REQUEST, "MISSING_HEADER", ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ProblemDetail> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return problem(HttpStatus.BAD_REQUEST, "INVALID_PARAMETER",
                "Parameter '%s' has an invalid value".formatted(ex.getName()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ProblemDetail> handleUnreadableBody(HttpMessageNotReadableException ex) {
        return problem(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST_BODY", "The request body could not be parsed");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ProblemDetail> handleIntegrityViolation(DataIntegrityViolationException ex) {
        String message = rootMessage(ex);
        log.debug("Data integrity violation: {}", message);
        if (message != null && message.contains("ux_ledger_transaction_idempotency")) {
            // Same key, two concurrent requests: the loser retries and gets the replay.
            HttpHeaders headers = new HttpHeaders();
            headers.set(HttpHeaders.RETRY_AFTER, "1");
            return problem(HttpStatus.CONFLICT, "IDEMPOTENCY_REQUEST_IN_PROGRESS",
                    "A movement with this Idempotency-Key is being recorded; retry to read the result", headers);
        }
        return problem(HttpStatus.CONFLICT, "DATA_INTEGRITY_VIOLATION",
                "The request conflicts with the current state of the resource");
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ResponseEntity<ProblemDetail> handleOptimisticLock(OptimisticLockingFailureException ex) {
        return problem(HttpStatus.CONFLICT, "CONCURRENT_MODIFICATION",
                "The resource was modified concurrently; retry the request");
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ProblemDetail> handleAccessDenied(AccessDeniedException ex) {
        return problem(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "The caller is not allowed to perform this action");
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> handleUnexpected(Exception ex) {
        log.error("Unhandled exception", ex);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR",
                "An unexpected error occurred; quote the traceId when contacting support");
    }

    private static HttpStatus statusFor(DomainErrorCode code) {
        return switch (code) {
            case INSUFFICIENT_FUNDS,
                 ACCOUNT_NOT_ACTIVE,
                 ACCOUNT_BALANCE_NOT_ZERO,
                 ACCOUNT_TERMINAL_STATE -> HttpStatus.CONFLICT;
            case INVALID_AMOUNT,
                 CURRENCY_MISMATCH,
                 SAME_ACCOUNT_TRANSFER -> HttpStatus.UNPROCESSABLE_CONTENT;
        };
    }

    private static ResponseEntity<ProblemDetail> problem(HttpStatus status, String code, String detailMessage) {
        return problem(status, code, detailMessage, new HttpHeaders());
    }

    private static ResponseEntity<ProblemDetail> problem(HttpStatus status, String code, String detailMessage,
                                                        HttpHeaders headers) {
        return ResponseEntity.status(status).headers(headers).body(base(status, code, detailMessage));
    }

    private static ProblemDetail base(HttpStatusCode status, String code, String detailMessage) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(status, detailMessage);
        detail.setType(URI.create(TYPE_BASE + code.toLowerCase().replace('_', '-')));
        detail.setTitle(titleFor(status));
        detail.setProperty("code", code);
        String correlationId = MDC.get(CorrelationIdFilter.MDC_KEY);
        if (correlationId != null) {
            detail.setProperty("traceId", correlationId);
        }
        return detail;
    }

    private static String titleFor(HttpStatusCode status) {
        HttpStatus resolved = HttpStatus.resolve(status.value());
        return resolved == null ? "Request failed" : resolved.getReasonPhrase();
    }

    private static String rootMessage(Throwable throwable) {
        Throwable current = throwable;
        String last = current.getMessage();
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
            if (current.getMessage() != null) {
                last = current.getMessage();
            }
        }
        return last;
    }
}
