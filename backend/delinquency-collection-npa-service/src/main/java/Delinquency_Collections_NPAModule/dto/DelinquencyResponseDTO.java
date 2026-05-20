package Delinquency_Collections_NPAModule.dto;

import Delinquency_Collections_NPAModule.enums.Status;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class DelinquencyResponseDTO {
    private Long loanId;
    private Integer dpd;
    private String currentBucket;
    private Status accountStatus;
    private String message; // Extra field not in Entity

    // Enriched fields populated by CollectionsService via Feign calls to
    // loan-account-and-disburse-service (customerName) and loan-servicing-service
    // (overdueAmount = sum of DUE/OVERDUE installment totalDue). Best-effort:
    // null / zero if the upstream service is unavailable.
    private String customerName;
    private java.math.BigDecimal overdueAmount;
}
