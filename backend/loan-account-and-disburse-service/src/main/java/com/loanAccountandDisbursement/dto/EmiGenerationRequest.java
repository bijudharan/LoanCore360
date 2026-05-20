package com.loanAccountandDisbursement.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class EmiGenerationRequest {
    private Long loanAccountId;
    private BigDecimal sanctionedAmount;
    private BigDecimal annualInterestRate;
    private Integer tenureMonths;
    private LocalDate startDate;
}