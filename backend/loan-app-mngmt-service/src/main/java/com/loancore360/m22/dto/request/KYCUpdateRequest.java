package com.loancore360.m22.dto.request;

import com.loancore360.m22.constant.KYCStatus;
import jakarta.validation.constraints.NotNull;

public record KYCUpdateRequest(

        @NotNull(message = "KYC status is required")
        KYCStatus kycStatus,

        String remarks
) {}
