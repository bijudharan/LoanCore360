package Delinquency_Collections_NPAModule.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Mirror of the NotificationRequest payload that notification-service
 * expects on POST /notifications/internal. Field order must match the
 * downstream DTO's @AllArgsConstructor signature:
 *   userId, applicationId, message, category, status.
 *
 * For collections outreach: applicationId is the customer's loan
 * application id (so customer can drill back), category is "DELINQUENCY"
 * and status is a short tag like "OVERDUE" or "REMINDER".
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class NotificationRequest {
    private Long userId;
    private Long applicationId;
    private String message;
    private String category;
    private String status;
}
