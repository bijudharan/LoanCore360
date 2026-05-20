package com.Loan360.Notification.dto;

import com.Loan360.Notification.enums.NotificationCategory;
import jakarta.validation.constraints.NotNull;

/**
 * Inbound payload for POST /notifications/internal.
 *
 * applicationId is intentionally nullable: not every notification is
 * tied to a loan application. Examples that pass null here:
 *   - ACCOUNT_SECURITY password-reset notifications (identity-service)
 *   - cross-loan NPA escalations addressed to a customer, not one app
 *   - future system-wide announcements
 * The Notification entity column is nullable too, so storing null is
 * safe end-to-end. Removing this @NotNull is what unblocks the admin
 * password-reset flow — the 400 "applicationId: must not be null"
 * fired here when identity-service correctly passed null.
 *
 * status is intentionally a free-form String rather than an enum: the
 * downstream callers cover the loan-application lifecycle
 * (APPROVED / REJECTED / DRAFT / UNDER_REVIEW) AND loan-servicing
 * conditions (OVERDUE / NPA / RECOVERED). Forcing an enum here meant
 * the delinquency-collection-npa-service's notifyCustomer call failed
 * with a Jackson 400 every time the message tag was "NPA" or "OVERDUE".
 * String passthrough keeps the contract open to any tag the caller
 * needs to attach.
 */
public record NotificationRequest(
        @NotNull Long userId,
        Long applicationId,
        @NotNull String message,
        @NotNull NotificationCategory category,
        @NotNull String status
) {}
