package com.loancore360.m22.dto.request;

public record NotificationRequest(
        Long userId,
        Long applicationId,
        String message,
        String category,
        String status
) {}