package com.loancore360.loan_servicing_service.dto;

import com.loancore360.loan_servicing_service.enums.RepaymentComponent;
import com.loancore360.loan_servicing_service.enums.RepaymentMode;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class RepaymentRequest {

    @NotNull(message = "Loan account ID is required")
    private Long loanAccountId;

    @NotNull(message = "Paid date is required")
    private LocalDate paidDate;

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
    private BigDecimal amount;

    @NotNull(message = "Payment mode is required")
    private RepaymentMode mode;

    @NotNull(message = "Repayment component is required")
    private RepaymentComponent component;

    private String referenceNo;

    private String remarks;
}
