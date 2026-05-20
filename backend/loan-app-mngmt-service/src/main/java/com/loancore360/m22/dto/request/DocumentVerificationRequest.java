package com.loancore360.m22.dto.request;

import com.loancore360.m22.constant.VerificationStatus;
import jakarta.validation.constraints.NotNull;

public record DocumentVerificationRequest(

        @NotNull(message = "Verification status is required")
        VerificationStatus verificationStatus,

        String verificationRemarks
) {}
