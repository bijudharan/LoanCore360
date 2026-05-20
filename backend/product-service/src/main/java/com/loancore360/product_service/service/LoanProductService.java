package com.loancore360.product_service.service;

import com.loancore360.product_service.dto.request.LoanProductRequest;
import com.loancore360.product_service.dto.response.LoanProductResponse;
import com.loancore360.product_service.enums.Category;
import com.loancore360.product_service.enums.ProductStatus;
import org.springframework.data.domain.Page;


import org.springframework.data.domain.Pageable;
import java.math.BigDecimal;
import java.util.List;

public interface LoanProductService {

    LoanProductResponse createProduct(LoanProductRequest request);
    LoanProductResponse getProductById(Long productId);
    LoanProductResponse getFullDetails(Long productId);
    Page<LoanProductResponse> getAll(Pageable pageable);
    List<LoanProductResponse> getByCategory(Category category);
    List<LoanProductResponse> getByStatus(ProductStatus status);
    List<LoanProductResponse> findEligibleProducts(BigDecimal amount,Integer tenureMonths);
    LoanProductResponse update(Long productId, LoanProductRequest request);
    LoanProductResponse changeStatus(Long productId, ProductStatus newStatus);
    void delete(Long productId);










}