package com.loancore360.analytics.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ParKpiDto {

    private BigDecimal totalPortfolioOutstanding;

    private BigDecimal par30Amount;
    private BigDecimal par30Ratio;

    private BigDecimal par60Amount;
    private BigDecimal par60Ratio;

    private BigDecimal par90Amount;
    private BigDecimal par90Ratio;

    private LocalDate asOfDate;
}
