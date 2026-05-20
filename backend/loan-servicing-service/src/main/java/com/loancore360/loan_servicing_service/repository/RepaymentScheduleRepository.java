package com.loancore360.loan_servicing_service.repository;

import com.loancore360.loan_servicing_service.entity.RepaymentSchedule;
import com.loancore360.loan_servicing_service.enums.ScheduleStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Repository
public interface RepaymentScheduleRepository extends JpaRepository<RepaymentSchedule, Long> {

    List<RepaymentSchedule> findByLoanAccountIdOrderByInstallmentNo(Long loanAccountId);

    List<RepaymentSchedule> findByLoanAccountIdAndStatus(Long loanAccountId, ScheduleStatus status);

    List<RepaymentSchedule> findByStatusAndDueDateBefore(ScheduleStatus status, LocalDate date);

    boolean existsByLoanAccountId(Long loanAccountId);

    void deleteByLoanAccountId(Long loanAccountId);

    // ── Analytics ─────────────────────────────────────────────────────────────
    @Query("SELECT COALESCE(SUM(rs.totalDue), 0) FROM RepaymentSchedule rs WHERE rs.dueDate BETWEEN :from AND :to")
    BigDecimal sumTotalDueBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

    long countByStatus(ScheduleStatus status);

    @Query("SELECT rs.loanAccountId, SUM(rs.totalDue) " +
            "FROM RepaymentSchedule rs " +
            "WHERE rs.status = com.loancore360.loan_servicing_service.enums.ScheduleStatus.OVERDUE " +
            "GROUP BY rs.loanAccountId")
    List<Object[]> sumOverdueTotalDueByLoan();
}
