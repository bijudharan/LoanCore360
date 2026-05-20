package com.loancore360.loan_servicing_service.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class InterestAccrualRequest {

    @NotNull(message = "Loan account ID is required")
    private Long loanAccountId;

    @NotNull(message = "Period start date is required")
    private LocalDate periodStart;

    @NotNull(message = "Period end date is required")
    private LocalDate periodEnd;

    @NotNull(message = "Interest amount is required")
    @DecimalMin(value = "0.01", message = "Interest amount must be greater than zero")
    private BigDecimal interestAmount;

    @NotNull(message = "Posted date is required")
    private LocalDate postedDate;
}
