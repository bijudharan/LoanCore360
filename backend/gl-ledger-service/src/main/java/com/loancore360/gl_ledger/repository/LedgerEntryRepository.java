package com.loancore360.gl_ledger.repository;

import com.loancore360.gl_ledger.entity.LedgerEntry;
import com.loancore360.gl_ledger.enums.EntryType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {

    // Find all entries for a specific loan account, newest first.
    // Spring reads "findBy LoanAccountId OrderBy EntryDate Desc"
    // and generates: SELECT * FROM ledger_entry WHERE loan_account_id = ?
    //                ORDER BY entry_date DESC
    List<LedgerEntry> findByLoanAccountIdOrderByEntryDateDesc(Long loanAccountId);

    // Find entries for a loan account filtered by entry type (DEBIT or CREDIT).
    // Spring generates: SELECT * FROM ledger_entry
    //                   WHERE loan_account_id = ? AND entry_type = ?
    //                   ORDER BY entry_date DESC
    List<LedgerEntry> findByLoanAccountIdAndEntryTypeOrderByEntryDateDesc(
            Long loanAccountId, EntryType entryType);

    // Find entries by source (DISBURSEMENT, REPAYMENT, CHARGE).
    List<LedgerEntry> findBySourceOrderByEntryDateDesc(String source);

    // Custom JPQL query to calculate the net balance for a loan account.
    // Logic:
    //   Sum of all CREDIT entries (repayments coming in)
    //   MINUS
    //   Sum of all DEBIT entries (disbursements going out)
    //
    // Result:
    //   Positive number = customer has overpaid (rare)
    //   Negative number = customer still owes money (normal during loan)
    //   Zero            = loan fully repaid
    //
    // COALESCE(x, 0) - if no entries exist, return 0 instead of NULL
    // This is JPQL (Java Persistence Query Language):
    //   Uses CLASS names (LedgerEntry) not TABLE names (ledger_entry)
    //   Uses FIELD names (loanAccountId) not COLUMN names (loan_account_id)
    @Query("""
           SELECT
               COALESCE(SUM(CASE WHEN e.entryType = 'CREDIT' THEN e.amount ELSE 0 END), 0)
               -
               COALESCE(SUM(CASE WHEN e.entryType = 'DEBIT'  THEN e.amount ELSE 0 END), 0)
           FROM LedgerEntry e
           WHERE e.loanAccountId = :loanAccountId
           """)
    BigDecimal calculateBalanceForAccount(@Param("loanAccountId") Long loanAccountId);
}