package com.loancore360.product_service.service.impl;

import com.loancore360.product_service.dto.request.ChargeRuleRequest;
import com.loancore360.product_service.dto.response.ChargeRuleResponse;
import com.loancore360.product_service.entity.ChargeRule;
import com.loancore360.product_service.entity.LoanProduct;
import com.loancore360.product_service.enums.ChargeMode;
import com.loancore360.product_service.enums.ChargeType;
import com.loancore360.product_service.exception.BusinessValidationException;
import com.loancore360.product_service.exception.ResourceNotFoundException;
import com.loancore360.product_service.repository.ChargeRuleRepository;
import com.loancore360.product_service.repository.LoanProductRepository;
import com.loancore360.product_service.service.ChargeRuleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class ChargeRuleServiceImpl implements ChargeRuleService {

    private final ChargeRuleRepository chargeRepository;
    private final LoanProductRepository productRepository;

    @Override
    @Transactional
    public ChargeRuleResponse addCharge(Long productId, ChargeRuleRequest request) {
        LoanProduct product = fetchProductOrThrow(productId);
        validateChargeRequest(request);

        if (chargeRepository.existsByLoanProduct_ProductIdAndChargeTypeAndIsDeletedFalse(
                productId, request.getChargeType())) {
            throw new BusinessValidationException(
                "A '" + request.getChargeType()
                    + "' charge already exists for this product. Update it instead.");
        }

        ChargeRule charge = ChargeRule.builder()
                .loanProduct(product)
                .chargeType(request.getChargeType())
                .amount(request.getAmount())
                .mode(request.getMode())
                .build();

        ChargeRule saved = chargeRepository.save(charge);
        log.info("Added ChargeRule [id={}] type={} mode={} to product [id={}]",
                saved.getChargeId(), saved.getChargeType(),
                saved.getMode().name(), productId);
        return toResponse(saved);
    }

    @Override
    public List<ChargeRuleResponse> getChargesForProduct(Long productId) {
        ensureProductExists(productId);
        return chargeRepository.findByLoanProduct_ProductIdAndIsDeletedFalse(productId)
                .stream().map(this::toResponse).toList();
    }

    @Override
    public Optional<ChargeRuleResponse> getChargeByType(Long productId, ChargeType chargeType) {
        ensureProductExists(productId);
        return chargeRepository
                .findByLoanProduct_ProductIdAndChargeTypeAndIsDeletedFalse(productId, chargeType)
                .map(this::toResponse);
    }

    @Override
    @Transactional
    public ChargeRuleResponse updateCharge(Long productId, Long chargeId,
                                           ChargeRuleRequest request) {
        ChargeRule charge = fetchChargeOrThrow(productId, chargeId);
        validateChargeRequest(request);

        if (!charge.getChargeType().equals(request.getChargeType())
                && chargeRepository.existsByLoanProduct_ProductIdAndChargeTypeAndIsDeletedFalse(
                        productId, request.getChargeType())) {
            throw new BusinessValidationException(
                "A '" + request.getChargeType() + "' charge already exists for this product.");
        }

        charge.setChargeType(request.getChargeType());
        charge.setAmount(request.getAmount());
        charge.setMode(request.getMode());

        log.info("Updated ChargeRule [id={}] on product [id={}]", chargeId, productId);
        return toResponse(chargeRepository.save(charge));
    }

    @Override
    @Transactional
    public void deleteCharge(Long productId, Long chargeId) {
        ChargeRule charge = fetchChargeOrThrow(productId, chargeId);

        charge.setDeleted(true);
        charge.setDeletedAt(LocalDateTime.now());
        chargeRepository.save(charge);

        log.warn("Soft deleted ChargeRule [id={}] from product [id={}] at {}",
                chargeId, productId, charge.getDeletedAt());
    }

    // ------------------------------------------------------------------ HELPERS

    private LoanProduct fetchProductOrThrow(Long productId) {
        return productRepository.findByProductIdAndIsDeletedFalse(productId)
                .orElseThrow(() -> ResourceNotFoundException.of("LoanProduct", productId));
    }

    private void ensureProductExists(Long productId) {
        productRepository.findByProductIdAndIsDeletedFalse(productId)
                .orElseThrow(() -> ResourceNotFoundException.of("LoanProduct", productId));
    }

    private ChargeRule fetchChargeOrThrow(Long productId, Long chargeId) {
        ChargeRule charge = chargeRepository.findByChargeIdAndIsDeletedFalse(chargeId)
                .orElseThrow(() -> ResourceNotFoundException.of("ChargeRule", chargeId));
        if (!charge.getLoanProduct().getProductId().equals(productId))
            throw new BusinessValidationException(
                "ChargeRule " + chargeId + " does not belong to product " + productId);
        return charge;
    }

    private void validateChargeRequest(ChargeRuleRequest req) {
        if (req.getMode() == ChargeMode.Percent
                && req.getAmount().compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new BusinessValidationException("Percentage charge amount cannot exceed 100.");
        }
    }

    private ChargeRuleResponse toResponse(ChargeRule c) {
        return ChargeRuleResponse.builder()
                .chargeId(c.getChargeId())
                .productId(c.getLoanProduct().getProductId())
                .chargeType(c.getChargeType())
                .amount(c.getAmount())
                .mode(c.getMode())
                .modeLabel(c.getMode() != null ? c.getMode().name() : null)
                .deletedAt(c.getDeletedAt())
                .build();
    }
}
