package Delinquency_Collections_NPAModule.repository;

import Delinquency_Collections_NPAModule.entity.DelinquencyRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DelinquencyRepository extends JpaRepository<DelinquencyRecord, Long> {
    Optional<DelinquencyRecord> findByLoanAccountId(Long loanAccountId);
    // ── Analytics ─────────────────────────────────────────────────────────────
    List<DelinquencyRecord> findByBucket(String bucket);

    long countByBucket(String bucket);

    @Query("SELECT dr.bucket, COUNT(dr), " +
            "GROUP_CONCAT(dr.loanAccountId) " +
            "FROM DelinquencyRecord dr " +
            "GROUP BY dr.bucket")
    List<Object[]> getBucketSummaryWithLoanIds();

    // For cross-service PAR (Portfolio at Risk) calculation: distinct loan
    // account IDs whose days_past_due exceeds the given threshold. Consumed
    // by loan-account-and-disburse-service via Feign.
    @Query("SELECT DISTINCT dr.loanAccountId FROM DelinquencyRecord dr WHERE dr.daysPastDue > :dpd")
    List<Long> findLoanAccountIdsByDpdGreaterThan(@Param("dpd") int dpd);
}
