package com.loanAccountandDisbursement.dto;

import jakarta.persistence.Column;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor

public class LoanAccountDTO {

    private Long applicationId;

    private String loanNumber;

    private BigDecimal sanctionedAmount;

    private Double interestRate;

    private Integer tenureMonths;

    private BigDecimal emiAmount;
}
