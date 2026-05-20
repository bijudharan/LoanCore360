package com.loancore360.loan_servicing_service.dto;

public record NotificationRequest(
        Long userId,
        Long applicationId,
        String message,
        String category,
        String status
) {}