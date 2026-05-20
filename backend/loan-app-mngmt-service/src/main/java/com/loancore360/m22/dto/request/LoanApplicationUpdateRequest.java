package com.loancore360.m22.dto.request;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record LoanApplicationUpdateRequest(

        Long productId,

        @Positive(message = "Requested amount must be positive")
        BigDecimal requestedAmount,

        @Min(value = 1, message = "Minimum tenure is 1 month")
        @Max(value = 360, message = "Maximum tenure is 360 months")
        Integer tenureMonths,

        String remarks
) {}
