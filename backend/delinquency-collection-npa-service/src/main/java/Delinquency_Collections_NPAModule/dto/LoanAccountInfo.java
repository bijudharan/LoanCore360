package Delinquency_Collections_NPAModule.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

/**
 * Slim view of the LoanAccount response we get from
 * loan-account-and-disburse-service's internal endpoint.
 *
 * applicationId is required for the customer-notification path
 * (loanAccountId → applicationId → customerUserId via loan-app-mngmt)
 * and for cross-loan NPA propagation (loanAccountId → applicationId →
 * customerId → other loans of same customer).
 *
 * customerName is still here for dashboard enrichment. status lets us
 * skip already-closed or already-NPA loans during cross-loan propagation
 * so we don't write redundant status updates.
 *
 * @JsonIgnoreProperties means new upstream fields don't break us.
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class LoanAccountInfo {
    private Long loanAccountId;
    private Long applicationId;
    private String customerName;
    private String status;
}
