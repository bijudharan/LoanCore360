package com.loanAccountandDisbursement.dto;

import lombok.Data;

@Data
public class LedgerEntryResponse {
    private Long entryId;
    private Long loanAccountId;
    private String entryType;
    private java.math.BigDecimal amount;
    private java.time.LocalDateTime entryDate;
    private String narrative;
    private String source;
    private Long referenceId;
}