package com.loancore360.m22.dto.request;

import com.loancore360.m22.constant.LoanApplicationStatus;
import jakarta.validation.constraints.NotNull;

public record StatusUpdateRequest(

        @NotNull(message = "Status is required")
        LoanApplicationStatus status,

        String remarks
) {}
