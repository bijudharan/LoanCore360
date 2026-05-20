package com.loancore360.analytics.dto.response;

import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BucketSummaryDto {

    private String bucket;
    private Long accountCount;
    private BigDecimal totalOverdueAmount;
}
