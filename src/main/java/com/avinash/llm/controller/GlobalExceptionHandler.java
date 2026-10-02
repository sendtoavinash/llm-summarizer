package com.avinash.llm.controller;

import com.avinash.llm.service.SchemaValidationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Instant;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;

/**
 * Maps failures to meaningful HTTP status codes:
 * <ul>
 *   <li>400 — request validation failures</li>
 *   <li>422 — the model kept returning schema-invalid output after retries</li>
 *   <li>429 — upstream rate limit exhausted</li>
 *   <li>504 — LLM call timed out</li>
 *   <li>502 — other upstream errors</li>
 * </ul>
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(WebExchangeBindException.class)
    public ResponseEntity<ApiError> handleValidation(WebExchangeBindException ex) {
        String message = ex.getFieldErrors().stream()
                .map(f -> f.getField() + ": " + f.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return build(HttpStatus.BAD_REQUEST, message);
    }

    @ExceptionHandler(SchemaValidationException.class)
    public ResponseEntity<ApiError> handleSchema(SchemaValidationException ex) {
        log.error("Schema validation failed after retries: {}", ex.getMessage());
        return build(HttpStatus.UNPROCESSABLE_ENTITY,
                "LLM did not return schema-valid output: " + ex.getMessage());
    }

    @ExceptionHandler(TimeoutException.class)
    public ResponseEntity<ApiError> handleTimeout(TimeoutException ex) {
        return build(HttpStatus.GATEWAY_TIMEOUT, "LLM call timed out");
    }

    @ExceptionHandler(WebClientResponseException.class)
    public ResponseEntity<ApiError> handleUpstream(WebClientResponseException ex) {
        if (ex.getStatusCode().value() == 429) {
            return build(HttpStatus.TOO_MANY_REQUESTS, "Upstream rate limit exceeded");
        }
        log.error("Upstream LLM error {}: {}", ex.getStatusCode(), ex.getMessage());
        return build(HttpStatus.BAD_GATEWAY, "Upstream LLM error");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleGeneric(Exception ex) {
        log.error("Unhandled error", ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error");
    }

    private ResponseEntity<ApiError> build(HttpStatus status, String message) {
        ApiError error = new ApiError(status.value(), status.getReasonPhrase(), message, Instant.now());
        return ResponseEntity.status(status).body(error);
    }
}
