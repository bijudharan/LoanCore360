package com.loan.identity_service.exception;

/**
 * Thrown when registration (or any other create operation) tries to insert a
 * row that violates a uniqueness constraint we know about up front, e.g. an
 * email or username that is already taken. Mapped to HTTP 409 Conflict in
 * GlobalExceptionHandler so the frontend can show the actual reason instead
 * of the generic 500 fallback.
 */
public class DuplicateResourceException extends RuntimeException {
    public DuplicateResourceException(String message) {
        super(message);
    }
}
