package com.loancore360.loan_servicing_service.dto;

import com.loancore360.loan_servicing_service.enums.RepaymentComponent;
import com.loancore360.loan_servicing_service.enums.RepaymentMode;
import com.loancore360.loan_servicing_service.enums.RepaymentStatus;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
public class RepaymentResponse {

    private Long repaymentId;
    private Long loanAccountId;
    private LocalDate paidDate;
    private BigDecimal amount;
    private RepaymentMode mode;
    private RepaymentComponent component;
    private RepaymentStatus status;
    private String referenceNo;
    private String remarks;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
