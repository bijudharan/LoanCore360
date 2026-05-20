package com.loancore360.product_service.controller;

import com.loancore360.product_service.dto.request.ChargeRuleRequest;
import com.loancore360.product_service.dto.response.ApiResponse;
import com.loancore360.product_service.dto.response.ChargeRuleResponse;
import com.loancore360.product_service.enums.ChargeType;
import com.loancore360.product_service.service.ChargeRuleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/loan-products/{productId}/charge-rules")
@RequiredArgsConstructor
public class ChargeRuleController {

    private final ChargeRuleService chargeRuleService;

    /** POST /api/v1/loan-products/{productId}/charge-rules */
    @PostMapping
    // WHY: Only Bank Admin configures charges and fees
    public ResponseEntity<ApiResponse<ChargeRuleResponse>> addCharge(
            @PathVariable Long productId,
            @Valid @RequestBody ChargeRuleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Charge rule added", chargeRuleService.addCharge(productId, request)));
    }

    /** GET /api/v1/loan-products/{productId}/charge-rules */
    @GetMapping
    // WHY: All internal staff can view charges
    public ResponseEntity<ApiResponse<List<ChargeRuleResponse>>> getCharges(@PathVariable Long productId) {
        return ResponseEntity.ok(ApiResponse.success(chargeRuleService.getChargesForProduct(productId)));
    }

    /**
     * GET /api/v1/loan-products/{productId}/charge-rules/by-type?chargeType=Processing
     * Fetch the processing fee before disbursement.
     */
    @GetMapping("/by-type")
    // WHY: /by-type is also called by Disbursement Service
    // to get Processing fee before disbursing
    public ResponseEntity<ApiResponse<ChargeRuleResponse>> getByType(
            @PathVariable Long productId,
            @RequestParam ChargeType chargeType) {
        return chargeRuleService.getChargeByType(productId, chargeType)
                .map(r -> ResponseEntity.ok(ApiResponse.success(r)))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.error("No " + chargeType + " charge found for product " + productId)));
    }

    /** PUT /api/v1/loan-products/{productId}/charge-rules/{chargeId} */
    @PutMapping("/{chargeId}")
    // WHY: Charge updates are Bank Admin only
    public ResponseEntity<ApiResponse<ChargeRuleResponse>> updateCharge(
            @PathVariable Long productId,
            @PathVariable Long chargeId,
            @Valid @RequestBody ChargeRuleRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                "Charge rule updated", chargeRuleService.updateCharge(productId, chargeId, request)));
    }

    /** DELETE /api/v1/loan-products/{productId}/charge-rules/{chargeId} */
    @DeleteMapping("/{chargeId}")
    public ResponseEntity<ApiResponse<Void>> deleteCharge(
            @PathVariable Long productId,
            @PathVariable Long chargeId) {
        chargeRuleService.deleteCharge(productId, chargeId);
        return ResponseEntity.ok(ApiResponse.success("Charge rule deleted", null));
    }
}
