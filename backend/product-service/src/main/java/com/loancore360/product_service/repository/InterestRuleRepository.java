package com.loancore360.product_service.repository;

import com.loancore360.product_service.entity.InterestRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface InterestRuleRepository extends JpaRepository<InterestRule, Long> {

    List<InterestRule> findByLoanProduct_ProductIdAndIsDeletedFalseOrderByEffectiveFromDesc(Long productId);
    // CHANGED: added AndIsDeletedFalse - soft-deleted rules hidden from history

    Optional<InterestRule> findByRuleIdAndIsDeletedFalse(Long ruleId);
    // NEW: used in fetchRuleOrThrow - soft-deleted rule returns 404

    @Query("""
           SELECT r FROM InterestRule r
           WHERE r.loanProduct.productId = :productId
             AND r.isDeleted = false
             AND r.effectiveFrom <= :onDate
             AND (r.effectiveTo IS NULL OR r.effectiveTo >= :onDate)
           ORDER BY r.effectiveFrom DESC
           """)
    List<InterestRule> findEffectiveRulesOnDate(@Param("productId") Long productId,
                                                @Param("onDate") LocalDate onDate);
    // CHANGED: added r.isDeleted = false
    // Critical - Disbursement Service calls this - must never return deleted rates

    default Optional<InterestRule> findCurrentEffectiveRate(Long productId) {
        List<InterestRule> results = findEffectiveRulesOnDate(productId, LocalDate.now());
        return results.isEmpty() ? Optional.empty() : Optional.of(results.get(0));
        // No change here - already uses findEffectiveRulesOnDate
        // which now filters isDeleted = false automatically
    }

    @Query("""
           SELECT COUNT(r) > 0 FROM InterestRule r
           WHERE r.loanProduct.productId = :productId
             AND r.isDeleted = false
             AND (:excludeRuleId IS NULL OR r.ruleId <> :excludeRuleId)
             AND r.effectiveFrom <= :proposedTo
             AND (r.effectiveTo IS NULL OR r.effectiveTo >= :proposedFrom)
           """)
    boolean existsOverlappingRule(
            @Param("productId") Long productId,
            @Param("proposedFrom") LocalDate proposedFrom,
            @Param("proposedTo") LocalDate proposedTo,
            @Param("excludeRuleId") Long excludeRuleId);
    // CHANGED: added r.isDeleted = false
    // Soft-deleted rules must not block new rule creation
}