package com.loancore360.gl_ledger.entity;

import com.loancore360.gl_ledger.enums.EntryType;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "ledger_entry")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LedgerEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long entryId;

    // Which loan account does this entry belong to?
    // Not a foreign key relationship - just the ID from loan-acc-disburse service
    // We keep it as a plain Long because GL ledger is a separate service
    // and doesn't directly join to LoanAccount table
    @Column(name = "loan_account_id", nullable = false)
    private Long loanAccountId;

    // DEBIT or CREDIT - stored as String in DB ("DEBIT"/"CREDIT")
    // @Enumerated(STRING) means store the name not the position number
    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false, length = 10)
    private EntryType entryType;

    // BigDecimal for money - NEVER use float or double for money
    // float/double have rounding errors: 0.1 + 0.2 = 0.30000000000000004
    // BigDecimal is exact: 0.1 + 0.2 = 0.3
    // precision=18 = max 18 digits total, scale=2 = max 2 decimal places
    @Column(name = "amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;

    // When this entry was posted to the ledger
    @Column(name = "entry_date", nullable = false)
    private LocalDateTime entryDate;

    // Human-readable description of why this entry was created
    // e.g. "Loan disbursement for LN-2026-001"
    // e.g. "EMI repayment - installment 3 of 24"
    // e.g. "Processing fee charged on disbursement"
    @Column(name = "narrative", nullable = false, length = 500)
    private String narrative;

    // Which service triggered this entry?
    // "DISBURSEMENT" / "REPAYMENT" / "CHARGE"
    // Useful for filtering and reporting
    @Column(name = "source", nullable = false, length = 50)
    private String source;

    // The ID of the triggering transaction in the source service
    // e.g. if source=DISBURSEMENT, this is the disbursementId from loan-acc-disburse
    // e.g. if source=REPAYMENT, this is the repaymentId
    // Useful for tracing back to the original transaction
    @Column(name = "reference_id")
    private Long referenceId;
}