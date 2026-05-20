package com.loancore360.loan_servicing_service.repository;

import com.loancore360.loan_servicing_service.entity.InterestAccrual;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Repository
public interface InterestAccrualRepository extends JpaRepository<InterestAccrual, Long> {

    List<InterestAccrual> findByLoanAccountIdOrderByPeriodStartDesc(Long loanAccountId);

    List<InterestAccrual> findByPostedDateBetween(LocalDate from, LocalDate to);

    @Query("SELECT COALESCE(SUM(a.interestAmount), 0) FROM InterestAccrual a WHERE a.loanAccountId = :loanAccountId")
    BigDecimal sumAccruedInterestByLoan(@Param("loanAccountId") Long loanAccountId);

    boolean existsByLoanAccountIdAndPeriodStartAndPeriodEnd(Long loanAccountId, LocalDate periodStart, LocalDate periodEnd);
    // ── Analytics ─────────────────────────────────────────────────────────────
    @Query("SELECT COALESCE(SUM(ia.interestAmount), 0) FROM InterestAccrual ia WHERE ia.periodStart >= :from AND ia.periodEnd <= :to")
    BigDecimal sumAccruedInterestBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);
}
