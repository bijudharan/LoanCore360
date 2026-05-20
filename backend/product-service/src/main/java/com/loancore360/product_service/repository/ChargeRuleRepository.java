package com.loancore360.product_service.repository;

import com.loancore360.product_service.entity.ChargeRule;
import com.loancore360.product_service.enums.ChargeType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ChargeRuleRepository extends JpaRepository<ChargeRule, Long> {

    List<ChargeRule> findByLoanProduct_ProductIdAndIsDeletedFalse(Long productId);
    // CHANGED: was findByLoanProduct_ProductId
    // Soft-deleted charges hidden from product charge list

    Optional<ChargeRule> findByLoanProduct_ProductIdAndChargeTypeAndIsDeletedFalse(
            Long productId, ChargeType chargeType);
    // CHANGED: was findByLoanProduct_ProductIdAndChargeType
    // Critical: Disbursement Service gets only active charges
    // Soft-deleted charge of same type is invisible

    boolean existsByLoanProduct_ProductIdAndChargeTypeAndIsDeletedFalse(
            Long productId, ChargeType chargeType);
    // CHANGED: was existsByLoanProduct_ProductIdAndChargeType
    // Critical: Duplicate check now ignores soft-deleted charges
    // Allows re-adding a charge type after soft deleting the old one

    Optional<ChargeRule> findByChargeIdAndIsDeletedFalse(Long chargeId);
    // NEW: used in fetchChargeOrThrow
    // Soft-deleted charge returns 404 - cannot update or delete it again
}