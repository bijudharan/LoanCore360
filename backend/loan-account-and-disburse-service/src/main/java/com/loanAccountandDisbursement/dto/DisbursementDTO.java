package com.loanAccountandDisbursement.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Disbursement DTO used both as the request body for POST /disbursement/disburse
 * and as the response payload for GET listings. The inbound payload only sets
 * loanAccountId/amount/mode; outbound additionally carries disbursementId,
 * disbursementDate, and status so the Operations history page can render
 * everything in one shot.
 */
@Data
@NoArgsConstructor
public class DisbursementDTO {
    private Long disbursementId;
    private Long loanAccountId;
    private BigDecimal amount;
    private String mode;
    private LocalDate disbursementDate;
    private String status;
}
