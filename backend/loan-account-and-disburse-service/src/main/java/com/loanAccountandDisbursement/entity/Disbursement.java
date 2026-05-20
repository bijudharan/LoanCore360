package com.loanAccountandDisbursement.entity;

import com.loanAccountandDisbursement.enums.DisbursementMode;
import com.loanAccountandDisbursement.enums.DisbursementStatus;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
@Data
@NoArgsConstructor
@Entity
@Table(name="disbursement")
public class Disbursement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long disbursementId;

    @ManyToOne
    @JoinColumn(name = "loan_account_id")
    private LoanAccount loanAccount;

    private BigDecimal amount;

    private LocalDate disbursementDate;

    @Enumerated(EnumType.STRING)
    private DisbursementMode mode;

    @Enumerated(EnumType.STRING)
    private DisbursementStatus status;
}
