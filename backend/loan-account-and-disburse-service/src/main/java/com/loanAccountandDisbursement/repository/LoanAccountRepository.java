package com.loanAccountandDisbursement.repository;

import com.loanAccountandDisbursement.entity.LoanAccount;
import com.loanAccountandDisbursement.enums.LoanStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface LoanAccountRepository extends JpaRepository<LoanAccount, Long> {
    Optional<LoanAccount> findByApplicationId(Long applicationId);

    // Used to resolve "all loan accounts for customer X" via the customer's
    // application list - see LoanAccountService.findByCustomerId().
    List<LoanAccount> findByApplicationIdIn(List<Long> applicationIds);

    // ── Analytics queries ─────────────────────────────────────────────────────
    long countByStatus(LoanStatus status);

    @Query("SELECT COALESCE(SUM(la.sanctionedAmount), 0) FROM LoanAccount la WHERE la.status = :status")
    BigDecimal sumSanctionedAmountByStatus(@Param("status") LoanStatus status);

    @Query("SELECT COALESCE(SUM(la.sanctionedAmount), 0) FROM LoanAccount la WHERE la.status IN ('ACTIVE', 'NPA')")
    BigDecimal sumTotalPortfolioOutstanding();

    // (loanAccountId, sanctionedAmount) per ACTIVE loan. The service layer
    // pairs these with principal-repaid amounts fetched via Feign from
    // loan-servicing-service to compute outstanding principal. We can't join
    // the `repayment` table here because it physically lives in a different
    // service's schema (loan_servicing_db).
    @Query("SELECT la.loanAccountId, la.sanctionedAmount FROM LoanAccount la WHERE la.status = com.loanAccountandDisbursement.enums.LoanStatus.ACTIVE")
    List<Object[]> findActiveLoanSanctionedAmounts();
}
