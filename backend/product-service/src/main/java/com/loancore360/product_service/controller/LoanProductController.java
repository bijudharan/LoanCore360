package com.loancore360.product_service.controller;

import com.loancore360.product_service.dto.request.LoanProductRequest;
import com.loancore360.product_service.dto.response.ApiResponse;
import com.loancore360.product_service.dto.response.LoanProductResponse;
import com.loancore360.product_service.enums.Category;
import com.loancore360.product_service.enums.ProductStatus;
import com.loancore360.product_service.service.LoanProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/loan-products")
@RequiredArgsConstructor
public class LoanProductController {

    private final LoanProductService productService;

    /** POST /api/v1/loan-products */
    @PostMapping
    // WHY: Only Bank Admin creates loan products
    // Branch Officer, Approver - read only, cannot create
    public ResponseEntity<ApiResponse<LoanProductResponse>> create(
            @Valid @RequestBody LoanProductRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Loan product created", productService.createProduct(request)));
    }

    /** GET /api/v1/loan-products?page=0&size=20 */
    @GetMapping
    // WHY: All internal staff can see product list
    // Branch Officer needs it to guide customers
    // Credit Approver needs it to assess applications
    public ResponseEntity<ApiResponse<Page<LoanProductResponse>>> getAll(
            @PageableDefault(size = 20, sort = "productId") Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(productService.getAll(pageable)));
    }

    /** GET /api/v1/loan-products/{productId} */
    @GetMapping("/{productId}")
    public ResponseEntity<ApiResponse<LoanProductResponse>> getById(@PathVariable Long productId) {
        return ResponseEntity.ok(ApiResponse.success(productService.getProductById(productId)));
    }

    /** GET /api/v1/loan-products/{productId}/full - product + all nested rules */
    @GetMapping("/{productId}/full")
    // Full details with rules - same read access
    public ResponseEntity<ApiResponse<LoanProductResponse>> getFullDetails(@PathVariable Long productId) {
        return ResponseEntity.ok(ApiResponse.success(productService.getFullDetails(productId)));
    }

    /** GET /api/v1/loan-products/by-category?category=TermLoan */
    @GetMapping("/by-category")
    public ResponseEntity<ApiResponse<List<LoanProductResponse>>> getByCategory(
            @RequestParam Category category) {
        return ResponseEntity.ok(ApiResponse.success(productService.getByCategory(category)));
    }

    /** GET /api/v1/loan-products/by-status?status=ACTIVE */
    @GetMapping("/by-status")
    public ResponseEntity<ApiResponse<List<LoanProductResponse>>> getByStatus(
            @RequestParam ProductStatus status) {
        return ResponseEntity.ok(ApiResponse.success(productService.getByStatus(status)));
    }

    /** GET /api/v1/loan-products/eligible?amount=500000&tenureMonths=24 */
    @GetMapping("/eligible")
    // WHY: This is also called by the Loan Application microservice
    // That service uses a service-account role: LOAN_APPLICATION_SERVICE
    public ResponseEntity<ApiResponse<List<LoanProductResponse>>> findEligible(
            @RequestParam BigDecimal amount,
            @RequestParam Integer tenureMonths) {
        return ResponseEntity.ok(ApiResponse.success(productService.findEligibleProducts(amount, tenureMonths)));
    }

    /** PUT /api/v1/loan-products/{productId} */
    @PutMapping("/{productId}")
    // WHY: Only Bank Admin can update product configuration
    public ResponseEntity<ApiResponse<LoanProductResponse>> update(
            @PathVariable Long productId,
            @Valid @RequestBody LoanProductRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Loan product updated", productService.update(productId, request)));
    }

    /** PATCH /api/v1/loan-products/{productId}/status?status=INACTIVE */
    @PatchMapping("/{productId}/status")
    // WHY: Status changes are administrative actions
    // Only Bank Admin controls product lifecycle
    public ResponseEntity<ApiResponse<LoanProductResponse>> changeStatus(
            @PathVariable Long productId,
            @RequestParam ProductStatus status) {
        return ResponseEntity.ok(ApiResponse.success("Status updated", productService.changeStatus(productId, status)));
    }

    /** DELETE /api/v1/loan-products/{productId} - only for INACTIVE/RETIRED */
    @DeleteMapping("/{productId}")
    // WHY: Only Bank Admin can soft-delete products
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long productId) {
        productService.delete(productId);
        return ResponseEntity.ok(ApiResponse.success("Loan product deleted", null));
    }
}
