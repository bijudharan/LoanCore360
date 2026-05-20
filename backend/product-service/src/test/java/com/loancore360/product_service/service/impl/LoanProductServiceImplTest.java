package com.loancore360.product_service.service.impl;

import com.loancore360.product_service.dto.request.LoanProductRequest;
import com.loancore360.product_service.dto.response.LoanProductResponse;
import com.loancore360.product_service.entity.InterestRule;
import com.loancore360.product_service.entity.LoanProduct;
import com.loancore360.product_service.enums.Category;
import com.loancore360.product_service.enums.InterestMethod;
import com.loancore360.product_service.enums.ProductStatus;
import com.loancore360.product_service.exception.BusinessValidationException;
import com.loancore360.product_service.exception.ResourceNotFoundException;
import com.loancore360.product_service.repository.InterestRuleRepository;
import com.loancore360.product_service.repository.LoanProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for LoanProductServiceImpl — covers the lifecycle invariants
 * the admin Products page depends on:
 *  - amount/tenure validation
 *  - name uniqueness on create
 *  - status transition rules: same-status reject, RETIRED terminal,
 *    ACTIVE → RETIRED direct blocked, INACTIVE → ACTIVE requires an
 *    active interest rule
 *  - delete is blocked while ACTIVE, soft-deletes otherwise
 */
@ExtendWith(MockitoExtension.class)
class LoanProductServiceImplTest {

    @Mock private LoanProductRepository productRepository;
    @Mock private InterestRuleRepository interestRuleRepository;

    @InjectMocks private LoanProductServiceImpl service;

    private LoanProductRequest validRequest;

    @BeforeEach
    void setUp() {
        validRequest = new LoanProductRequest();
        validRequest.setName("Home Loan Premium");
        validRequest.setProductCategory(Category.values()[0]);
        validRequest.setMinAmount(new BigDecimal("100000"));
        validRequest.setMaxAmount(new BigDecimal("5000000"));
        validRequest.setMinTenure(12);
        validRequest.setMaxTenure(240);
        validRequest.setInterestMethod(InterestMethod.values()[0]);
    }

    // ─────────────────────────────────────────────────────────────────
    // createProduct()
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("createProduct() persists a new ACTIVE product on the happy path")
    void create_happyPath_savesAsActive() {
        when(productRepository.existsByNameIgnoreCaseAndIsDeletedFalse("Home Loan Premium"))
                .thenReturn(false);
        when(productRepository.save(any(LoanProduct.class))).thenAnswer(inv -> {
            LoanProduct p = inv.getArgument(0);
            p.setProductId(1L);
            return p;
        });

        LoanProductResponse resp = service.createProduct(validRequest);

        assertNotNull(resp);
        ArgumentCaptor<LoanProduct> captor = ArgumentCaptor.forClass(LoanProduct.class);
        verify(productRepository).save(captor.capture());
        assertEquals(ProductStatus.ACTIVE, captor.getValue().getStatus(),
                "New products must start as ACTIVE");
        assertEquals("Home Loan Premium", captor.getValue().getName().trim());
    }

    @Test
    @DisplayName("createProduct() rejects maxAmount < minAmount")
    void create_invalidAmountRange_throws() {
        validRequest.setMinAmount(new BigDecimal("5000000"));
        validRequest.setMaxAmount(new BigDecimal("100000"));

        assertThrows(BusinessValidationException.class, () -> service.createProduct(validRequest));
        verify(productRepository, never()).save(any());
    }

    @Test
    @DisplayName("createProduct() rejects maxTenure < minTenure")
    void create_invalidTenureRange_throws() {
        validRequest.setMinTenure(240);
        validRequest.setMaxTenure(12);

        assertThrows(BusinessValidationException.class, () -> service.createProduct(validRequest));
    }

    @Test
    @DisplayName("createProduct() rejects duplicate product name")
    void create_duplicateName_throws() {
        when(productRepository.existsByNameIgnoreCaseAndIsDeletedFalse("Home Loan Premium"))
                .thenReturn(true);

        assertThrows(BusinessValidationException.class, () -> service.createProduct(validRequest));
        verify(productRepository, never()).save(any());
    }

    // ─────────────────────────────────────────────────────────────────
    // getProductById()
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getProductById() throws when the product is missing or soft-deleted")
    void getById_missing_throws() {
        when(productRepository.findByProductIdAndIsDeletedFalse(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.getProductById(99L));
    }

    // ─────────────────────────────────────────────────────────────────
    // changeStatus()
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("changeStatus() rejects a no-op (same → same)")
    void changeStatus_sameStatus_throws() {
        LoanProduct p = buildProduct(1L, ProductStatus.ACTIVE);
        when(productRepository.findByProductIdAndIsDeletedFalse(1L)).thenReturn(Optional.of(p));

        assertThrows(BusinessValidationException.class,
                () -> service.changeStatus(1L, ProductStatus.ACTIVE));
    }

    @Test
    @DisplayName("changeStatus() blocks any transition out of RETIRED (terminal)")
    void changeStatus_retiredIsTerminal() {
        LoanProduct p = buildProduct(1L, ProductStatus.RETIRED);
        when(productRepository.findByProductIdAndIsDeletedFalse(1L)).thenReturn(Optional.of(p));

        assertThrows(BusinessValidationException.class,
                () -> service.changeStatus(1L, ProductStatus.ACTIVE));
        assertThrows(BusinessValidationException.class,
                () -> service.changeStatus(1L, ProductStatus.INACTIVE));
    }

    @Test
    @DisplayName("changeStatus() blocks direct ACTIVE → RETIRED (must go via INACTIVE)")
    void changeStatus_activeToRetiredDirect_throws() {
        LoanProduct p = buildProduct(1L, ProductStatus.ACTIVE);
        when(productRepository.findByProductIdAndIsDeletedFalse(1L)).thenReturn(Optional.of(p));

        assertThrows(BusinessValidationException.class,
                () -> service.changeStatus(1L, ProductStatus.RETIRED));
    }

    @Test
    @DisplayName("changeStatus() blocks INACTIVE → ACTIVE when no active interest rule exists")
    void changeStatus_inactiveToActive_noRule_throws() {
        LoanProduct p = buildProduct(1L, ProductStatus.INACTIVE);
        when(productRepository.findByProductIdAndIsDeletedFalse(1L)).thenReturn(Optional.of(p));
        when(interestRuleRepository.findCurrentEffectiveRate(1L)).thenReturn(Optional.empty());

        assertThrows(BusinessValidationException.class,
                () -> service.changeStatus(1L, ProductStatus.ACTIVE));
    }

    @Test
    @DisplayName("changeStatus() allows INACTIVE → ACTIVE when an interest rule exists")
    void changeStatus_inactiveToActive_withRule_succeeds() {
        LoanProduct p = buildProduct(1L, ProductStatus.INACTIVE);
        InterestRule rule = new InterestRule();
        when(productRepository.findByProductIdAndIsDeletedFalse(1L)).thenReturn(Optional.of(p));
        when(interestRuleRepository.findCurrentEffectiveRate(1L)).thenReturn(Optional.of(rule));
        when(productRepository.save(any(LoanProduct.class))).thenAnswer(inv -> inv.getArgument(0));

        LoanProductResponse resp = service.changeStatus(1L, ProductStatus.ACTIVE);

        assertEquals(ProductStatus.ACTIVE, p.getStatus(),
                "Status should flip to ACTIVE when an active rule is in place");
        assertNotNull(resp);
    }

    @Test
    @DisplayName("changeStatus() allows ACTIVE → INACTIVE (deactivation is always allowed)")
    void changeStatus_activeToInactive_succeeds() {
        LoanProduct p = buildProduct(1L, ProductStatus.ACTIVE);
        when(productRepository.findByProductIdAndIsDeletedFalse(1L)).thenReturn(Optional.of(p));
        when(productRepository.save(any(LoanProduct.class))).thenAnswer(inv -> inv.getArgument(0));

        service.changeStatus(1L, ProductStatus.INACTIVE);

        assertEquals(ProductStatus.INACTIVE, p.getStatus());
    }

    // ─────────────────────────────────────────────────────────────────
    // delete()
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("delete() blocks soft-delete on an ACTIVE product")
    void delete_activeProduct_throws() {
        LoanProduct p = buildProduct(1L, ProductStatus.ACTIVE);
        when(productRepository.findByProductIdAndIsDeletedFalse(1L)).thenReturn(Optional.of(p));

        assertThrows(BusinessValidationException.class, () -> service.delete(1L));
    }

    @Test
    @DisplayName("delete() soft-deletes an INACTIVE product (sets isDeleted + deletedAt)")
    void delete_inactiveProduct_softDeletes() {
        LoanProduct p = buildProduct(1L, ProductStatus.INACTIVE);
        when(productRepository.findByProductIdAndIsDeletedFalse(1L)).thenReturn(Optional.of(p));
        when(productRepository.save(any(LoanProduct.class))).thenAnswer(inv -> inv.getArgument(0));

        service.delete(1L);

        assertTrue(p.isDeleted(), "Soft-delete flag must be set");
        assertNotNull(p.getDeletedAt(), "deletedAt timestamp must be stamped");
    }

    // ─────────────────────────────────────────────────────────────────
    // helpers
    // ─────────────────────────────────────────────────────────────────

    private LoanProduct buildProduct(Long id, ProductStatus status) {
        return LoanProduct.builder()
                .productId(id)
                .name("Home Loan Premium")
                .category(Category.values()[0])
                .minAmount(new BigDecimal("100000"))
                .maxAmount(new BigDecimal("5000000"))
                .minTenure(12)
                .maxTenure(240)
                .interestMethod(InterestMethod.values()[0])
                .status(status)
                .build();
    }
}
