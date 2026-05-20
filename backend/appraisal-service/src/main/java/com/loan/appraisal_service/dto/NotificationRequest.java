package com.loan.appraisal_service.dto;

public record NotificationRequest(
        Long userId,
        Long applicationId,
        String message,
        String category,
        String status
) {}