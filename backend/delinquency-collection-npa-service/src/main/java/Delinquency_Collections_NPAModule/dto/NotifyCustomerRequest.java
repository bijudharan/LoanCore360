package Delinquency_Collections_NPAModule.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Inbound body for POST /api/collections/notify/{loanId}. The Collections
 * officer writes a free-form message that's relayed to the customer via
 * notification-service. Length capped at 500 chars to keep the in-app
 * notification feed readable and to leave room for future SMS/email
 * channel mirroring.
 */
@Data
public class NotifyCustomerRequest {

    @NotBlank(message = "Message is required")
    @Size(max = 500, message = "Message must be 500 characters or less")
    private String message;
}
