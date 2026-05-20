package com.loancore360.m22.controller;

import com.loancore360.m22.constant.CustomerSegment;
import com.loancore360.m22.constant.CustomerStatus;
import com.loancore360.m22.constant.KYCStatus;
import com.loancore360.m22.dto.request.CustomerRequest;
import com.loancore360.m22.dto.request.KYCUpdateRequest;
import com.loancore360.m22.dto.response.ApiResponse;
import com.loancore360.m22.dto.response.CustomerResponse;
import com.loancore360.m22.dto.response.EligibilityResponse;
import com.loancore360.m22.dto.response.LoanApplicationResponse;
import com.loancore360.m22.service.CustomerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/customers")
@RequiredArgsConstructor
@Tag(name = "Customer Management", description = "APIs for managing bank customers - create, retrieve, update, delete, KYC and eligibility")
public class CustomerController {

    private final CustomerService customerService;

    // ─── CREATE ──────────────────────────────────────────────────────────────

    @PostMapping
    @Operation(summary = "Create a new customer", description = "Registers a new customer. Contact info must be unique.")
    public ResponseEntity<ApiResponse<CustomerResponse>> createCustomer(
            @Valid @RequestBody CustomerRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created("Customer created successfully", customerService.createCustomer(request)));
    }

    // ─── READ ─────────────────────────────────────────────────────────────────

    @GetMapping
    @Operation(summary = "Get all customers", description = "Returns the full list of customers.")
    public ResponseEntity<ApiResponse<List<CustomerResponse>>> getAllCustomers() {
        return ResponseEntity.ok(ApiResponse.ok(customerService.getAllCustomers()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get customer by ID")
    public ResponseEntity<ApiResponse<CustomerResponse>> getCustomerById(
            @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(customerService.getCustomerById(id)));
    }

    @GetMapping("/contact/{contactInfo}")
    @Operation(summary = "Find customer by contact info (email/phone)")
    public ResponseEntity<ApiResponse<CustomerResponse>> getCustomerByContactInfo(
            @PathVariable String contactInfo) {
        return ResponseEntity.ok(ApiResponse.ok(customerService.getCustomerByContactInfo(contactInfo)));
    }

    @GetMapping("/search")
    @Operation(summary = "Search customers by name (partial, case-insensitive)")
    public ResponseEntity<ApiResponse<List<CustomerResponse>>> searchCustomersByName(
            @Parameter(description = "Partial name to search") @RequestParam String name) {
        return ResponseEntity.ok(ApiResponse.ok(customerService.searchCustomersByName(name)));
    }

    @GetMapping("/segment/{segment}")
    @Operation(summary = "Get customers by segment", description = "Allowed values: RETAIL, CORPORATE")
    public ResponseEntity<ApiResponse<List<CustomerResponse>>> getCustomersBySegment(
            @PathVariable CustomerSegment segment) {
        return ResponseEntity.ok(ApiResponse.ok(customerService.getCustomersBySegment(segment)));
    }

    @GetMapping("/kyc-status/{kycStatus}")
    @Operation(summary = "Get customers by KYC status", description = "Allowed values: VERIFIED, PENDING, REJECTED")
    public ResponseEntity<ApiResponse<List<CustomerResponse>>> getCustomersByKYCStatus(
            @PathVariable KYCStatus kycStatus) {
        return ResponseEntity.ok(ApiResponse.ok(customerService.getCustomersByKYCStatus(kycStatus)));
    }

    @GetMapping("/status/{status}")
    @Operation(summary = "Get customers by account status", description = "Allowed values: ACTIVE, BLACKLISTED, CLOSED")
    public ResponseEntity<ApiResponse<List<CustomerResponse>>> getCustomersByStatus(
            @PathVariable CustomerStatus status) {
        return ResponseEntity.ok(ApiResponse.ok(customerService.getCustomersByStatus(status)));
    }

    @GetMapping("/count")
    @Operation(summary = "Get total customer count")
    public ResponseEntity<ApiResponse<Long>> countCustomers() {
        return ResponseEntity.ok(ApiResponse.ok(customerService.countCustomers()));
    }

    @GetMapping("/statistics")
    @Operation(summary = "Get customer statistics - totals by status and segment")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getCustomerStatistics() {
        return ResponseEntity.ok(ApiResponse.ok(customerService.getCustomerStatistics()));
    }

    // ─── UPDATE ───────────────────────────────────────────────────────────────

    @PutMapping("/{id}")
    @Operation(summary = "Full update of customer", description = "Replaces all customer fields. Contact info must remain unique.")
    public ResponseEntity<ApiResponse<CustomerResponse>> updateCustomer(
            @PathVariable Long id,
            @Valid @RequestBody CustomerRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Customer updated", customerService.updateCustomer(id, request)));
    }

    @PatchMapping("/{id}/kyc")
    @Operation(summary = "Update KYC status only")
    public ResponseEntity<ApiResponse<CustomerResponse>> updateKYCStatus(
            @PathVariable Long id,
            @Valid @RequestBody KYCUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("KYC status updated", customerService.updateKYCStatus(id, request)));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Update customer account status", description = "Changes account status: ACTIVE, BLACKLISTED, or CLOSED")
    public ResponseEntity<ApiResponse<CustomerResponse>> updateCustomerStatus(
            @PathVariable Long id,
            @RequestParam CustomerStatus status) {
        return ResponseEntity.ok(ApiResponse.ok("Customer status updated", customerService.updateCustomerStatus(id, status)));
    }

    // ─── USER LINKAGE ─────────────────────────────────────────────────────────

    @PatchMapping("/{id}/link-user")
    @Operation(summary = "Link a user account to a customer",
            description = "Links an identity-service userId to this customer. BRANCH_OFFICER/ADMIN only.")
    public ResponseEntity<ApiResponse<CustomerResponse>> linkUser(
            @PathVariable Long id,
            @RequestParam Long userId) {
        return ResponseEntity.ok(ApiResponse.ok(
                "User linked to customer successfully",
                customerService.linkUser(id, userId)));
    }

    // ─── DELETE ───────────────────────────────────────────────────────────────

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a customer", description = "Deletes a customer. Fails if any loan applications exist.")
    public ResponseEntity<ApiResponse<Void>> deleteCustomer(
            @PathVariable Long id) {
        customerService.deleteCustomer(id);
        return ResponseEntity.ok(ApiResponse.ok("Customer deleted successfully", null));
    }

    // ─── RELATED RESOURCES ────────────────────────────────────────────────────

    @GetMapping("/{id}/applications")
    @Operation(summary = "Get all loan applications for a customer")
    public ResponseEntity<ApiResponse<List<LoanApplicationResponse>>> getApplicationsByCustomer(
            @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(customerService.getApplicationsByCustomer(id)));
    }

    @GetMapping("/{id}/eligibility")
    @Operation(summary = "Check loan eligibility for a customer", description = "Validates age, KYC status, and account status")
    public ResponseEntity<ApiResponse<EligibilityResponse>> checkCustomerEligibility(
            @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(customerService.checkCustomerEligibility(id)));
    }

    // ─── INTERNAL (service-to-service Feign) ───────────────────────────────────
    //
    // Both endpoints sit under /api/v1/customers/internal/** and are gated
    // only by authenticated() in SecurityConfig. They are not meant for human
    // callers and are excluded from the audit log (every AuditAspect skips
    // URIs containing /internal/).
    //
    // GET /internal/{id}/status: cheap status probe used by
    //   loan-account-and-disburse-service before booking a loan account, so a
    //   BLACKLISTED customer (typically after an NPA flip on one of their
    //   other loans) cannot have new loans booked even from previously-
    //   approved applications.
    //
    // POST /internal/{id}/status: set the status. Used by
    //   delinquency-collection-npa-service when an NPA cascade requires
    //   blacklisting the underlying customer. The user-facing
    //   PATCH /{id}/status endpoint stays restricted to BRANCH_OFFICER/ADMIN
    //   for human-initiated state changes; this internal one keeps the
    //   automated path off the privileged matcher.

    @GetMapping("/internal/{id}/status")
    public ResponseEntity<String> getCustomerStatusInternal(@PathVariable Long id) {
        CustomerResponse c = customerService.getCustomerById(id);
        return ResponseEntity.ok(c.customerStatus());
    }

    @PostMapping("/internal/{id}/status")
    public ResponseEntity<CustomerResponse> setCustomerStatusInternal(
            @PathVariable Long id,
            @RequestParam CustomerStatus status) {
        return ResponseEntity.ok(customerService.updateCustomerStatus(id, status));
    }
}
