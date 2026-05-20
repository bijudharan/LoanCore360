package com.Loan360.Notification.dto;

import com.Loan360.Notification.enums.NotificationCategory;

import java.time.LocalDateTime;

public record NotificationResponse(
        Long notificationId,
        Long userId,
        Long applicationId,
        String message,
        NotificationCategory category,
        String status,
        boolean readStatus,
        LocalDateTime createdAt
) {}
