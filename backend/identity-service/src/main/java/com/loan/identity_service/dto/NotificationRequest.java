package com.loan.identity_service.dto;

/**
 * Payload sent to notification-service /notifications/internal.
 * Matches the shape used by the other services that integrate with
 * notifications. applicationId is nullable for non-loan-flow events
 * (e.g., a password reset is not tied to any application).
 */
public record NotificationRequest(
        Long userId,
        Long applicationId,
        String message,
        String category,
        String status
) {}
