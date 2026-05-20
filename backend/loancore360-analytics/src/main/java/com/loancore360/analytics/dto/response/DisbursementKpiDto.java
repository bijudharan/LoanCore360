package com.loancore360.analytics.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DisbursementKpiDto {

    private Long totalDisbursements;
    private BigDecimal totalDisbursedAmount;
    private BigDecimal averageDisbursementAmount;
    private Map<String, BigDecimal> disbursementsByMode;
    private LocalDate fromDate;
    private LocalDate toDate;
}
