package com.loancore360.gl_ledger.exception;

public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }

    // Static factory method - convenient way to create with standard message
    // Usage: throw ResourceNotFoundException.of("LedgerEntry", 42L)
    // Result: "LedgerEntry not found with id: 42"
    public static ResourceNotFoundException of(String resource, Long id) {
        return new ResourceNotFoundException(resource + " not found with id: " + id);
    }
}