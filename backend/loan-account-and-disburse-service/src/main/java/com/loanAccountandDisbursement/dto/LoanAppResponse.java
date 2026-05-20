package com.loanAccountandDisbursement.dto;

import lombok.Data;
import java.math.BigDecimal;

@Data
public class LoanAppResponse {
    private Long applicationId;
    private String status;
    private Long productId;
    private BigDecimal requestedAmount;
    private Integer tenureMonths;
    private String customerName;
    // customerId + customerStatus carried in for the blacklist check inside
    // createLoanAccount. Both come straight from loan-app-mngmt-service's
    // LoanApplicationResponse, which now exposes them. Treated as nullable
    // because legacy records / mid-roll-out responses may omit them.
    private Long customerId;
    private String customerStatus;
}