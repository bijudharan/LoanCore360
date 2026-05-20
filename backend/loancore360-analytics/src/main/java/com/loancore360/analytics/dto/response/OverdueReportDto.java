package com.loancore360.analytics.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OverdueReportDto {

    private List<BucketSummaryDto> buckets;
    private Long totalOverdueAccounts;
    private BigDecimal totalOverdueAmount;
    private LocalDate asOfDate;
}
