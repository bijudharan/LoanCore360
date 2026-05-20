package com.loancore360.m22.controller;

import com.loancore360.m22.constant.LoanApplicationStatus;
import com.loancore360.m22.dto.request.InternalStatusUpdateRequest;
import com.loancore360.m22.dto.request.LoanApplicationRequest;
import com.loancore360.m22.dto.request.LoanApplicationUpdateRequest;
import com.loancore360.m22.dto.request.RequestInfoRequest;
import com.loancore360.m22.dto.request.StatusUpdateRequest;
import com.loancore360.m22.dto.response.ApiResponse;
import com.loancore360.m22.dto.response.EligibilityResponse;
import com.loancore360.m22.dto.response.LoanApplicationResponse;
import com.loancore360.m22.dto.response.LoanDocumentResponse;
import com.loancore360.m22.entity.LoanApplication;
import com.loancore360.m22.exception.ResourceNotFoundException;
import com.loancore360.m22.service.LoanApplicationService;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/applications")
@RequiredArgsConstructor
@Tag(name = "Loan Application Management", description = "APIs for the full lifecycle of loan applications - create, submit, update, track, eligibility")
public class LoanApplicationController {

    private final LoanApplicationService applicationService;

    // ─── CREATE ──────────────────────────────────────────────────────────────

    @PostMapping
    @Operation(summary = "Create a new loan application", description = "Creates a loan application in DRAFT status. Customer must be ACTIVE.")
    public ResponseEntity<ApiResponse<LoanApplicationResponse>> createApplication(
            @Valid @RequestBody LoanApplicationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created("Application created in DRAFT status", applicationService.createApplication(request)));
    }

    // ─── READ ─────────────────────────────────────────────────────────────────

    @GetMapping
    @Operation(summary = "Get all loan applications")
    public ResponseEntity<ApiResponse<List<LoanApplicationResponse>>> getAllApplications() {
        return ResponseEntity.ok(ApiResponse.ok(applicationService.getAllApplications()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get loan application by ID")
    public ResponseEntity<ApiResponse<LoanApplicationResponse>> getApplicationById(
            @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(applicationService.getApplicationById(id)));
    }

    @GetMapping("/customer/{customerId}")
    @Operation(summary = "Get all applications for a customer", description = "Returns applications sorted by date descending.")
    public ResponseEntity<ApiResponse<List<LoanApplicationResponse>>> getApplicationsByCustomer(
            @PathVariable Long customerId) {
        return ResponseEntity.ok(ApiResponse.ok(applicationService.getApplicationsByCustomer(customerId)));
    }

    @GetMapping("/status/{status}")
    @Operation(summary = "Get applications by status", description = "Allowed: DRAFT, SUBMITTED, UNDER_REVIEW, APPROVED, REJECTED")
    public ResponseEntity<ApiResponse<List<LoanApplicationResponse>>> getApplicationsByStatus(
            @PathVariable LoanApplicationStatus status) {
        return ResponseEntity.ok(ApiResponse.ok(applicationService.getApplicationsByStatus(status)));
    }

    @GetMapping("/product/{productId}")
    @Operation(summary = "Get applications by product ID")
    public ResponseEntity<ApiResponse<List<LoanApplicationResponse>>> getApplicationsByProduct(
            @PathVariable Long productId) {
        return ResponseEntity.ok(ApiResponse.ok(applicationService.getApplicationsByProduct(productId)));
    }

    @GetMapping("/date-range")
    @Operation(summary = "Get applications within a date range")
    public ResponseEntity<ApiResponse<List<LoanApplicationResponse>>> getApplicationsByDateRange(
            @Parameter(description = "Start date (yyyy-MM-dd)") @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "End date (yyyy-MM-dd)") @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(ApiResponse.ok(applicationService.getApplicationsByDateRange(from, to)));
    }

    @GetMapping("/amount-range")
    @Operation(summary = "Get applications within a requested amount range")
    public ResponseEntity<ApiResponse<List<LoanApplicationResponse>>> getApplicationsByAmountRange(
            @Parameter(description = "Minimum amount") @RequestParam BigDecimal min,
            @Parameter(description = "Maximum amount") @RequestParam BigDecimal max) {
        return ResponseEntity.ok(ApiResponse.ok(applicationService.getApplicationsByAmountRange(min, max)));
    }

    @GetMapping("/statistics")
    @Operation(summary = "Get application statistics - count by status")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getApplicationStatistics() {
        return ResponseEntity.ok(ApiResponse.ok(applicationService.getApplicationStatistics()));
    }

    @GetMapping("/{id}/eligibility")
    @Operation(summary = "Run eligibility check for an application", description = "Checks customer status, KYC, age, amount, tenure, and document count.")
    public ResponseEntity<ApiResponse<EligibilityResponse>> checkEligibility(
            @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(applicationService.checkEligibility(id)));
    }

    // ─── UPDATE ───────────────────────────────────────────────────────────────

    @PutMapping("/{id}")
    @Operation(summary = "Update application fields", description = "Only allowed when status is DRAFT. Can update product, amount, tenure, remarks.")
    public ResponseEntity<ApiResponse<LoanApplicationResponse>> updateApplication(
            @PathVariable Long id,
            @Valid @RequestBody LoanApplicationUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Application updated", applicationService.updateApplication(id, request)));
    }

    @PatchMapping("/{id}/submit")
    @Operation(summary = "Submit a DRAFT application", description = "Transitions status from DRAFT to SUBMITTED.")
    public ResponseEntity<ApiResponse<LoanApplicationResponse>> submitApplication(
            @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Application submitted successfully", applicationService.submitApplication(id)));
    }


    @PatchMapping("/{id}/status")
    @Operation(summary = "Update application status", description = "Enforces allowed transitions: DRAFT→SUBMITTED, SUBMITTED→UNDER_REVIEW/REJECTED, UNDER_REVIEW→APPROVED/REJECTED/SUBMITTED.")
    public ResponseEntity<ApiResponse<LoanApplicationResponse>> updateApplicationStatus(
            @PathVariable Long id,
            @Valid @RequestBody StatusUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Status updated", applicationService.updateApplicationStatus(id, request)));
    }

    @PatchMapping("/{id}/remarks")
    @Operation(summary = "Update remarks/notes on an application")
    public ResponseEntity<ApiResponse<LoanApplicationResponse>> updateRemarks(
            @PathVariable Long id,
            @RequestParam String remarks) {
        return ResponseEntity.ok(ApiResponse.ok("Remarks updated", applicationService.updateRemarks(id, remarks)));
    }

    @PostMapping("/{id}/request-info")
    @Operation(
            summary = "Branch officer requests more info from the customer before submitting",
            description = "Only allowed on DRAFT applications. Overwrites remarks with the reason and notifies the customer."
    )
    public ResponseEntity<ApiResponse<LoanApplicationResponse>> requestMoreInfo(
            @PathVariable Long id,
            @Valid @RequestBody RequestInfoRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Customer notified. Application returned for more info.",
                applicationService.requestMoreInfoFromCustomer(id, request.reason())));
    }

    @PostMapping("/{id}/ready-for-review")
    @Operation(
            summary = "Customer confirms they've addressed the branch officer's request",
            description = "Clears the awaiting-customer flag so the application returns to the branch officer's active queue. Only valid on DRAFT applications where the branch officer had requested more info."
    )
    public ResponseEntity<ApiResponse<LoanApplicationResponse>> markReadyForReview(
            @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Marked ready. Your branch officer will review again shortly.",
                applicationService.markReadyForReview(id)));
    }

    // ─── DELETE ───────────────────────────────────────────────────────────────

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a loan application", description = "Only DRAFT applications can be deleted.")
    public ResponseEntity<ApiResponse<Void>> deleteApplication(
            @PathVariable Long id) {
        applicationService.deleteApplication(id);
        return ResponseEntity.ok(ApiResponse.ok("Application deleted successfully", null));
    }

    @Hidden
    @GetMapping("/internal/{id}")
    public ResponseEntity<ApiResponse<LoanApplicationResponse>> getApplicationInternal(
            @PathVariable Long id) {
        return ResponseEntity.ok(
                ApiResponse.ok(applicationService.getApplicationByIdInternal(id)));
    }

    @Hidden
    @PatchMapping("/internal/{id}/status")
    public ResponseEntity<ApiResponse<LoanApplicationResponse>> updateApplicationStatusInternal(
            @PathVariable Long id,
            @RequestBody InternalStatusUpdateRequest request) {
        return ResponseEntity.ok(
                ApiResponse.ok("Status updated internally",
                        applicationService.updateApplicationStatusInternal(id, request)));
    }
    @GetMapping("/internal/{id}/customer-user-id")
    public ResponseEntity<Long> getCustomerUserId(@PathVariable Long id) {
        return ResponseEntity.ok(
                applicationService.getCustomerUserIdByApplication(id));
    }

    // Returns the bank-internal customerId (not auth userId). Internal
    // endpoint - used by delinquency service to walk from a single loan
    // to all of that customer's loans for cross-loan NPA propagation.
    @GetMapping("/internal/{id}/customer-id")
    public ResponseEntity<Long> getCustomerId(@PathVariable Long id) {
        return ResponseEntity.ok(
                applicationService.getCustomerIdByApplication(id));
    }
}
