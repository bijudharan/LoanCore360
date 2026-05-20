package com.loancore360.loan_servicing_service.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class LoanAccountResponse {
    private Long loanAccountId;
    private Long applicationId;
    private String loanNumber;
    private BigDecimal sanctionedAmount;
    private Double interestRate;
    private Integer tenureMonths;
    private BigDecimal emiAmount;
    private LocalDate startDate;
    private String status;  // ACTIVE, CLOSED, NPA
}