package com.loancore360.gl_ledger.dto.request;

import com.loancore360.gl_ledger.enums.EntryType;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class LedgerEntryRequest {

    @NotNull(message = "Loan account ID is required")
    private Long loanAccountId;

    @NotNull(message = "Entry type is required")
    private EntryType entryType;

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
    @Digits(integer = 15, fraction = 2, message = "Amount must have at most 2 decimal places")
    private BigDecimal amount;

    @NotBlank(message = "Narrative is required")
    @Size(max = 500, message = "Narrative must not exceed 500 characters")
    private String narrative;

    @NotBlank(message = "Source is required")
    private String source;

    private Long referenceId;
}
