package com.loancore360.loan_servicing_service.dto;

import com.loancore360.loan_servicing_service.enums.RepaymentStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class RepaymentStatusUpdateRequest {

    @NotNull(message = "Status is required")
    private RepaymentStatus status;
}
