package com.loancore360.loan_servicing_service.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class EmiGenerationRequest {

    @NotNull(message = "Loan account ID is required")
    private Long loanAccountId;

    @NotNull(message = "Sanctioned amount is required")
    @DecimalMin(value = "1.0", message = "Sanctioned amount must be greater than zero")
    private BigDecimal sanctionedAmount;

    @NotNull(message = "Annual interest rate is required")
    @DecimalMin(value = "0.0", inclusive = false, message = "Interest rate must be greater than zero")
    @DecimalMax(value = "100.0", message = "Interest rate must be at most 100%")
    private BigDecimal annualInterestRate;

    @NotNull(message = "Tenure in months is required")
    @Min(value = 1, message = "Tenure must be at least 1 month")
    @Max(value = 600, message = "Tenure cannot exceed 600 months")
    private Integer tenureMonths;

    @NotNull(message = "EMI start date is required")
    private LocalDate startDate;
}
