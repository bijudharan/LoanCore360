package com.loancore360.m22.dto.request;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record LoanApplicationRequest(

        @NotNull(message = "Customer ID is required")
        Long customerId,

        @NotNull(message = "Product ID is required")
        Long productId,

        @NotNull(message = "Requested amount is required")
        @Positive(message = "Requested amount must be positive")
        @DecimalMin(value = "1000.00", message = "Minimum loan amount is 1000")
        BigDecimal requestedAmount,

        @NotNull(message = "Tenure is required")
        @Min(value = 1, message = "Minimum tenure is 1 month")
        @Max(value = 360, message = "Maximum tenure is 360 months")
        Integer tenureMonths,

        String remarks
) {}
