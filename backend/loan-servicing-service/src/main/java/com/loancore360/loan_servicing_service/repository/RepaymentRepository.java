package com.loancore360.loan_servicing_service.repository;

import com.loancore360.loan_servicing_service.entity.Repayment;
import com.loancore360.loan_servicing_service.enums.RepaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Repository
public interface RepaymentRepository extends JpaRepository<Repayment, Long> {

    List<Repayment> findByLoanAccountIdOrderByPaidDateDesc(Long loanAccountId);

    List<Repayment> findByLoanAccountIdAndStatus(Long loanAccountId, RepaymentStatus status);

    List<Repayment> findByPaidDateBetween(LocalDate from, LocalDate to);

    @Query("SELECT COALESCE(SUM(r.amount), 0) FROM Repayment r WHERE r.loanAccountId = :loanAccountId AND r.status = 'SUCCESS'")
    BigDecimal sumSuccessfulRepaymentsByLoan(@Param("loanAccountId") Long loanAccountId);
    // ── Analytics ─────────────────────────────────────────────────────────────
    @Query("SELECT COALESCE(SUM(r.amount), 0) FROM Repayment r WHERE r.paidDate BETWEEN :from AND :to AND r.status = 'SUCCESS'")
    BigDecimal sumCollectedBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

    // Total successful PRINCIPAL repayments grouped by loan account.
    // Consumed by loan-account-and-disburse-service via Feign so it can compute
    // outstanding principal without a cross-schema SQL join.
    @Query("SELECT r.loanAccountId, COALESCE(SUM(r.amount), 0) " +
           "FROM Repayment r " +
           "WHERE r.component = com.loancore360.loan_servicing_service.enums.RepaymentComponent.PRINCIPAL " +
           "  AND r.status = com.loancore360.loan_servicing_service.enums.RepaymentStatus.SUCCESS " +
           "GROUP BY r.loanAccountId")
    List<Object[]> sumPrincipalRepaidGroupByLoan();
}
