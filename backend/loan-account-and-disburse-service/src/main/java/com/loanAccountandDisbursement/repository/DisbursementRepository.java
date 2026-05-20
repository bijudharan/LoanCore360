package com.loanAccountandDisbursement.repository;

import com.loanAccountandDisbursement.entity.Disbursement;
import com.loanAccountandDisbursement.entity.LoanAccount;
import com.loanAccountandDisbursement.enums.DisbursementStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Repository
public interface DisbursementRepository extends JpaRepository<Disbursement, Long> {

    List<Disbursement> findByLoanAccount(LoanAccount loanAccount);

    // ── Analytics queries ─────────────────────────────────────────────────────
    @Query("SELECT COALESCE(SUM(d.amount), 0) FROM Disbursement d " +
            "WHERE d.disbursementDate BETWEEN :from AND :to " +
            "AND d.status = com.loanAccountandDisbursement.enums.DisbursementStatus.POSTED")
    BigDecimal sumPostedAmountBetween(@Param("from") LocalDate from,
                                      @Param("to") LocalDate to);

    long countByDisbursementDateBetweenAndStatus(LocalDate from, LocalDate to,
                                                 DisbursementStatus status);

    @Query("SELECT d.mode, SUM(d.amount) FROM Disbursement d " +
            "WHERE d.disbursementDate BETWEEN :from AND :to " +
            "AND d.status = com.loanAccountandDisbursement.enums.DisbursementStatus.POSTED " +
            "GROUP BY d.mode")
    List<Object[]> sumAmountGroupByMode(@Param("from") LocalDate from,
                                        @Param("to") LocalDate to);
}