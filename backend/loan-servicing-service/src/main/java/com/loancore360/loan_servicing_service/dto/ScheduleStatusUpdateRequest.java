package com.loancore360.loan_servicing_service.dto;

import com.loancore360.loan_servicing_service.enums.ScheduleStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ScheduleStatusUpdateRequest {

    @NotNull(message = "Status is required")
    private ScheduleStatus status;
}
