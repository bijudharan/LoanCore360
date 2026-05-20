package com.loanAccountandDisbursement.entity;


import com.loanAccountandDisbursement.enums.LoanStatus;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
@Data
@NoArgsConstructor
@Entity
@Table(name="loan_account")
public class LoanAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long loanAccountId;

    private Long applicationId;

    @Column(unique = true)
    private String loanNumber;

    private BigDecimal sanctionedAmount;

    private Double interestRate;

    private Integer tenureMonths;

    private BigDecimal emiAmount;

    private LocalDate startDate;

    @Enumerated(EnumType.STRING)
    private LoanStatus status;

    // Not persisted - populated at read-time from loan-app-mngmt-service via Feign
    @Transient
    private String customerName;

    // Not persisted - sum of DUE/OVERDUE installments fetched from loan-servicing
    @Transient
    private BigDecimal outstandingAmount;
}
