package com.loancore360.analytics.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NpaKpiDto {

    private Long totalNpaAccounts;
    private BigDecimal totalNpaOutstanding;
    private BigDecimal totalPortfolioOutstanding;
    private BigDecimal npaRatio;
    private LocalDate asOfDate;
}
