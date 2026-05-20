package Delinquency_Collections_NPAModule.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class RepaymentScheduleResponse {
    private Long scheduleId;
    private Long loanAccountId;
    private Integer installmentNo;
    private LocalDate dueDate;
    private BigDecimal principalDue;
    private BigDecimal interestDue;
    private BigDecimal totalDue;
    private String status; // DUE, PAID, OVERDUE
}
