package com.loanAccountandDisbursement.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * Minimal mirror of loan-servicing-service's RepaymentScheduleResponse -
 * only the fields needed for outstanding-amount computation.
 */
@Data
public class ScheduleItem {
    private Long scheduleId;
    private BigDecimal totalDue;
    private String status;   // DUE / OVERDUE / PAID - string to avoid enum coupling
}
