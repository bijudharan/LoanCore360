package com.loancore360.product_service.repository;

import com.loancore360.product_service.entity.LoanProduct;
import com.loancore360.product_service.enums.Category;
import com.loancore360.product_service.enums.ProductStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface LoanProductRepository extends JpaRepository<LoanProduct, Long> {

    // ---- All queries now filter isDeleted = false ----

    List<LoanProduct> findByStatusAndIsDeletedFalse(ProductStatus status);
    // CHANGED: was findByStatus - now excludes soft-deleted

    List<LoanProduct> findByCategoryAndIsDeletedFalse(Category category);
    // CHANGED: was findByCategory - now excludes soft-deleted

    boolean existsByNameIgnoreCaseAndIsDeletedFalse(String name);
    // CHANGED: was existsByNameIgnoreCase
    // Critical: soft-deleted product names can now be reused

    Optional<LoanProduct> findByProductIdAndIsDeletedFalse(Long productId);
    // NEW: used in fetchOrThrow - soft-deleted product returns empty → 404

    @Query("""
           SELECT p FROM LoanProduct p
           WHERE p.isDeleted = false
             AND p.status = com.loancore360.product_service.enums.ProductStatus.ACTIVE
             AND p.minAmount <= :amount
             AND p.maxAmount >= :amount
             AND p.minTenure <= :tenureMonths
             AND p.maxTenure >= :tenureMonths
           """)
    List<LoanProduct> findEligibleProducts(@Param("amount") BigDecimal amount,
                                           @Param("tenureMonths") Integer tenureMonths);
    // CHANGED: added p.isDeleted = false - soft-deleted never shown as eligible

    Page<LoanProduct> findByIsDeletedFalse(Pageable pageable);
    // CHANGED: was findAll(Pageable) - now excludes soft-deleted from all-products list
}