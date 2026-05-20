package com.loancore360.gl_ledger.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiResponse<T> {

    private final boolean success;
    private final String message;
    private final T data;
    private final String error;

    @Builder.Default
    private final LocalDateTime timestamp = LocalDateTime.now();

    // ── Static factory methods - convenient ways to create responses ──

    // Success with message and data
    // Usage: ApiResponse.success("Entry posted", ledgerEntryResponse)
    public static <T> ApiResponse<T> success(String message, T data) {
        return ApiResponse.<T>builder()
                .success(true)
                .message(message)
                .data(data)
                .build();
    }

    // Success with data only - uses default message
    // Usage: ApiResponse.success(listOfEntries)
    public static <T> ApiResponse<T> success(T data) {
        return success("Operation successful", data);
    }

    // Error response - no data, just error message
    // Usage: ApiResponse.error("Loan account not found")
    public static <T> ApiResponse<T> error(String errorMessage) {
        return ApiResponse.<T>builder()
                .success(false)
                .error(errorMessage)
                .build();
    }
}