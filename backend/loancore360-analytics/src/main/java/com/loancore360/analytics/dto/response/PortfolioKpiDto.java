package com.loancore360.analytics.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PortfolioKpiDto {

    private Long totalActiveLoans;
    private Long totalClosedLoans;
    private Long totalNpaLoans;
    private BigDecimal totalSanctionedAmount;
    private BigDecimal totalDisbursedAmount;
    private BigDecimal totalOutstandingPrincipal;
    private BigDecimal averageLoanSize;
    private LocalDate asOfDate;
}
