package com.loancore360.loan_servicing_service.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
public class InterestAccrualResponse {

    private Long accrualId;
    private Long loanAccountId;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private BigDecimal interestAmount;
    private LocalDate postedDate;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
