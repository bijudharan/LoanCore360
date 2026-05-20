package com.loancore360.analytics.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CollectionEfficiencyDto {

    private BigDecimal totalEmiDemand;
    private BigDecimal totalCollected;
    private BigDecimal collectionEfficiency;
    private LocalDate fromDate;
    private LocalDate toDate;
}
