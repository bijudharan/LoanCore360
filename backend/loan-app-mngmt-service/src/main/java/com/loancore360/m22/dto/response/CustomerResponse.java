package com.loancore360.m22.dto.response;

import java.time.LocalDate;

public record CustomerResponse(
        Long customerId,
        Long userId,
        String name,
        LocalDate dob,
        String contactInfo,
        String kycStatus,
        String segment,
        String customerStatus,
        long applicationCount
) {}