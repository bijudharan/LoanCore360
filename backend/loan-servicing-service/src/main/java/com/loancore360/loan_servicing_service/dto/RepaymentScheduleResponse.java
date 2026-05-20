package com.loancore360.loan_servicing_service.dto;

import com.loancore360.loan_servicing_service.enums.ScheduleStatus;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
public class RepaymentScheduleResponse {

    private Long scheduleId;
    private Long loanAccountId;
    private Integer installmentNo;
    private LocalDate dueDate;
    private BigDecimal principalDue;
    private BigDecimal interestDue;
    private BigDecimal totalDue;
    private ScheduleStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
