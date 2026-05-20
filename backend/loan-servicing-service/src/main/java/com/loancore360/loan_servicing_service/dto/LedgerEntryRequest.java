package com.loancore360.loan_servicing_service.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class LedgerEntryRequest {
    private Long loanAccountId;
    private String entryType;
    private BigDecimal amount;
    private String narrative;
    private String source;
    private Long referenceId;
}