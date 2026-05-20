package com.loancore360.product_service.service.impl;

import com.loancore360.product_service.dto.request.LoanProductRequest;
import com.loancore360.product_service.dto.response.ChargeRuleResponse;
import com.loancore360.product_service.dto.response.InterestRuleResponse;
import com.loancore360.product_service.dto.response.LoanProductResponse;
import com.loancore360.product_service.entity.LoanProduct;
import com.loancore360.product_service.enums.*;
import com.loancore360.product_service.exception.BusinessValidationException;
import com.loancore360.product_service.exception.ResourceNotFoundException;
import com.loancore360.product_service.repository.InterestRuleRepository;
import com.loancore360.product_service.repository.LoanProductRepository;
import com.loancore360.product_service.service.LoanProductService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class LoanProductServiceImpl implements LoanProductService {

    private final LoanProductRepository productRepository;
    private final InterestRuleRepository interestRuleRepository;
    // Used in changeStatus() to verify an active interest rule exists
    // before allowing INACTIVE → ACTIVE transition

    @Override
    @Transactional
    public LoanProductResponse createProduct(LoanProductRequest request) {
        validateAmountAndTenure(request);
        ensureNameUnique(request.getName().trim(), null);

        LoanProduct product = LoanProduct.builder()
                .name(request.getName().trim())
                .category(request.getProductCategory())
                .minAmount(request.getMinAmount())
                .maxAmount(request.getMaxAmount())
                .minTenure(request.getMinTenure())
                .maxTenure(request.getMaxTenure())
                .interestMethod(request.getInterestMethod())
                .status(ProductStatus.ACTIVE)
                .build();

        LoanProduct saved = productRepository.save(product);
        log.info("Created LoanProduct [id={}] name={}", saved.getProductId(), saved.getName());
        return toResponse(saved, false);
    }

    @Override
    public LoanProductResponse getProductById(Long productId) {
        return toResponse(fetchOrThrow(productId), false);
    }

    @Override
    public LoanProductResponse getFullDetails(Long productId) {
        return toResponse(fetchOrThrow(productId), true);
    }

    @Override
    public Page<LoanProductResponse> getAll(Pageable pageable) {
        return productRepository.findByIsDeletedFalse(pageable)
                .map(p -> toResponse(p, false));
    }

    @Override
    public List<LoanProductResponse> getByCategory(Category category) {
        return productRepository.findByCategoryAndIsDeletedFalse(category).stream()
                .map(p -> toResponse(p, false)).toList();
    }

    @Override
    public List<LoanProductResponse> getByStatus(ProductStatus status) {
        return productRepository.findByStatusAndIsDeletedFalse(status).stream()
                .map(p -> toResponse(p, false)).toList();
    }

    @Override
    public List<LoanProductResponse> findEligibleProducts(BigDecimal amount, Integer tenureMonths) {
        return productRepository.findEligibleProducts(amount, tenureMonths).stream()
                .map(p -> toResponse(p, false)).toList();
    }

    @Override
    @Transactional
    public LoanProductResponse update(Long productId, LoanProductRequest request) {
        LoanProduct product = fetchOrThrow(productId);
        validateAmountAndTenure(request);
        ensureNameUnique(request.getName().trim(), productId);

        product.setName(request.getName().trim());
        product.setCategory(request.getProductCategory());
        product.setMinAmount(request.getMinAmount());
        product.setMaxAmount(request.getMaxAmount());
        product.setMinTenure(request.getMinTenure());
        product.setMaxTenure(request.getMaxTenure());
        product.setInterestMethod(request.getInterestMethod());

        log.info("Updated LoanProduct [id={}]", productId);
        return toResponse(productRepository.save(product), false);
    }

    @Override
    @Transactional
    public LoanProductResponse changeStatus(Long productId, ProductStatus newStatus) {
        LoanProduct product = fetchOrThrow(productId);
        ProductStatus currentStatus = product.getStatus();

        // No-op - reject if same status requested
        if (currentStatus == newStatus) {
            throw new BusinessValidationException(
                "Product is already in " + currentStatus + " status.");
        }

        // RETIRED is terminal - no transitions out
        if (currentStatus == ProductStatus.RETIRED) {
            throw new BusinessValidationException(
                "A RETIRED product cannot be reactivated or changed. " +
                "Retirement is permanent. Create a new product instead.");
        }

        // ACTIVE → RETIRED blocked - must go through INACTIVE first
        if (currentStatus == ProductStatus.ACTIVE && newStatus == ProductStatus.RETIRED) {
            throw new BusinessValidationException(
                "Cannot retire an ACTIVE product directly. " +
                "Set it to INACTIVE first, then RETIRED.");
        }

        // INACTIVE → ACTIVE requires an active interest rule
        // A product with no rate cannot accept loan applications
        if (currentStatus == ProductStatus.INACTIVE && newStatus == ProductStatus.ACTIVE) {
            boolean hasActiveRule = interestRuleRepository
                    .findCurrentEffectiveRate(productId)
                    .isPresent();
            if (!hasActiveRule) {
                throw new BusinessValidationException(
                    "Cannot activate this product. " +
                    "No active interest rule is configured. " +
                    "Add an interest rule with a current effectiveFrom date first.");
            }
        }

        product.setStatus(newStatus);
        log.info("Changed LoanProduct [id={}] status: {} → {}", productId, currentStatus, newStatus);
        return toResponse(productRepository.save(product), false);
    }

    @Override
    @Transactional
    public void delete(Long productId) {
        LoanProduct product = fetchOrThrow(productId);

        if (ProductStatus.ACTIVE == product.getStatus()) {
            throw new BusinessValidationException(
                "Cannot delete an ACTIVE product. " +
                "Change its status to INACTIVE or RETIRED first.");
        }

        product.setDeleted(true);
        product.setDeletedAt(LocalDateTime.now());
        productRepository.save(product);

        log.warn("Soft deleted LoanProduct [id={}] at {}", productId, product.getDeletedAt());
    }

    // ------------------------------------------------------------------ HELPERS

    private LoanProduct fetchOrThrow(Long productId) {
        return productRepository.findByProductIdAndIsDeletedFalse(productId)
                .orElseThrow(() -> ResourceNotFoundException.of("LoanProduct", productId));
    }

    private void validateAmountAndTenure(LoanProductRequest request) {
        if (request.getMaxAmount().compareTo(request.getMinAmount()) < 0)
            throw new BusinessValidationException("maxAmount must be >= minAmount");
        if (request.getMaxTenure().compareTo(request.getMinTenure()) < 0)
            throw new BusinessValidationException("maxTenure must be >= minTenure");
    }

    private void ensureNameUnique(String name, Long excludeId) {
        if (!productRepository.existsByNameIgnoreCaseAndIsDeletedFalse(name)) return;
        if (excludeId != null) {
            productRepository.findByProductIdAndIsDeletedFalse(excludeId).ifPresent(existing -> {
                if (!existing.getName().equalsIgnoreCase(name))
                    throw new BusinessValidationException(
                        "A loan product named '" + name + "' already exists.");
            });
        } else {
            throw new BusinessValidationException(
                "A loan product named '" + name + "' already exists.");
        }
    }

    LoanProductResponse toResponse(LoanProduct p, boolean includeRules) {
        LoanProductResponse.LoanProductResponseBuilder b = LoanProductResponse.builder()
                .productId(p.getProductId())
                .name(p.getName())
                .category(p.getCategory())
                .minAmount(p.getMinAmount())
                .maxAmount(p.getMaxAmount())
                .minTenure(p.getMinTenure())
                .maxTenure(p.getMaxTenure())
                .interestMethod(p.getInterestMethod())
                .status(p.getStatus())
                .deletedAt(p.getDeletedAt());

        if (includeRules) {
            b.interestRules(p.getInterestRules().stream().map(r ->
                    InterestRuleResponse.builder()
                            .ruleId(r.getRuleId())
                            .productId(p.getProductId())
                            .rate(r.getRate())
                            .effectiveFrom(r.getEffectiveFrom())
                            .effectiveTo(r.getEffectiveTo())
                            .currentlyActive(r.getEffectiveTo() == null
                                    || !r.getEffectiveTo().isBefore(LocalDate.now()))
                            .build()).toList());

            b.chargeRules(p.getChargeRules().stream().map(c ->
                    ChargeRuleResponse.builder()
                            .chargeId(c.getChargeId())
                            .productId(p.getProductId())
                            .chargeType(c.getChargeType())
                            .amount(c.getAmount())
                            .mode(c.getMode())
                            .modeLabel(c.getMode() != null ? c.getMode().name() : null)
                            .build()).toList());
        }
        return b.build();
    }
}
