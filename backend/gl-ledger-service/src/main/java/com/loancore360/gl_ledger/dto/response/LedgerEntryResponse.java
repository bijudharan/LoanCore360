package com.loancore360.gl_ledger.dto.response;

import com.loancore360.gl_ledger.enums.EntryType;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Builder
public class LedgerEntryResponse {

    private Long entryId;

    private Long loanAccountId;

    private EntryType entryType;

    private BigDecimal amount;

    private LocalDateTime entryDate;

    private String narrative;

    private String source;

    private Long referenceId;
}