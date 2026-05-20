package com.loancore360.product_service.controller;

import com.loancore360.product_service.dto.request.CloseInterestRuleRequest;
import com.loancore360.product_service.dto.request.InterestRuleRequest;
import com.loancore360.product_service.dto.response.ApiResponse;
import com.loancore360.product_service.dto.response.InterestRuleResponse;
import com.loancore360.product_service.service.InterestRuleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/loan-products/{productId}/interest-rules")
@RequiredArgsConstructor
public class InterestRuleController {

    private final InterestRuleService interestRuleService;

    @PostMapping
    public ResponseEntity<ApiResponse<InterestRuleResponse>> addRule(
            @PathVariable Long productId,
            @Valid @RequestBody InterestRuleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Interest rule added",
                        interestRuleService.addRule(productId, request)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<InterestRuleResponse>>> getRules(
            @PathVariable Long productId) {
        return ResponseEntity.ok(ApiResponse.success(
                interestRuleService.getRulesForProduct(productId)));
    }

    @GetMapping("/current")
    public ResponseEntity<ApiResponse<InterestRuleResponse>> getCurrentRate(
            @PathVariable Long productId) {
        return interestRuleService.getCurrentEffectiveRate(productId)
                .map(r -> ResponseEntity.ok(ApiResponse.success(r)))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.error(
                                "No active interest rule found for product " + productId)));
    }

    @PutMapping("/{ruleId}")
    // Only allowed for FUTURE rules (not yet active)
    public ResponseEntity<ApiResponse<InterestRuleResponse>> updateRule(
            @PathVariable Long productId,
            @PathVariable Long ruleId,
            @Valid @RequestBody InterestRuleRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Interest rule updated",
                interestRuleService.updateRule(productId, ruleId, request)));
    }

    @PatchMapping("/{ruleId}/close")
    // Correct way to end an active rule - sets effectiveTo only
    public ResponseEntity<ApiResponse<InterestRuleResponse>> closeRule(
            @PathVariable Long productId,
            @PathVariable Long ruleId,
            @Valid @RequestBody CloseInterestRuleRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Interest rule closed",
                interestRuleService.closeRule(productId, ruleId, request)));
    }

    @DeleteMapping("/{ruleId}")
    // Only allowed for inactive/future rules - active rules must be closed first
    public ResponseEntity<ApiResponse<Void>> deleteRule(
            @PathVariable Long productId,
            @PathVariable Long ruleId) {
        interestRuleService.deleteRule(productId, ruleId);
        return ResponseEntity.ok(ApiResponse.success("Interest rule deleted", null));
    }
}