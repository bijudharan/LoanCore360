package com.loancore360.loan_servicing_service.controller;

import com.loancore360.loan_servicing_service.dto.ApiResponse;
import com.loancore360.loan_servicing_service.dto.RepaymentRequest;
import com.loancore360.loan_servicing_service.dto.RepaymentResponse;
import com.loancore360.loan_servicing_service.dto.RepaymentStatusUpdateRequest;
import com.loancore360.loan_servicing_service.service.RepaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/repayments")
@RequiredArgsConstructor
public class RepaymentController {

    private final RepaymentService repaymentService;

    /**
     * POST /api/v1/repayments
     * Records a new loan repayment. Automatically reconciles the schedule.
     */
    @PostMapping
    public ResponseEntity<ApiResponse<RepaymentResponse>> recordRepayment(
            @Valid @RequestBody RepaymentRequest request) {
        RepaymentResponse response = repaymentService.recordRepayment(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Repayment recorded successfully", response));
    }

    /**
     * GET /api/v1/repayments/loan/{loanAccountId}
     * Lists all repayments for a given loan account.
     */
    @GetMapping("/loan/{loanAccountId}")
    public ResponseEntity<ApiResponse<List<RepaymentResponse>>> getRepaymentsByLoan(
            @PathVariable Long loanAccountId) {
        return ResponseEntity.ok(
                ApiResponse.success("Repayments retrieved", repaymentService.getRepaymentsByLoan(loanAccountId)));
    }

    /**
     * GET /api/v1/repayments/{repaymentId}
     * Retrieves a specific repayment by ID.
     */
    @GetMapping("/{repaymentId}")
    public ResponseEntity<ApiResponse<RepaymentResponse>> getRepaymentById(@PathVariable Long repaymentId) {
        return ResponseEntity.ok(
                ApiResponse.success("Repayment retrieved", repaymentService.getRepaymentById(repaymentId)));
    }

    /**
     * PATCH /api/v1/repayments/{repaymentId}/status
     * Updates the status of a repayment (e.g., mark as FAILED).
     */
    @PatchMapping("/{repaymentId}/status")
    public ResponseEntity<ApiResponse<RepaymentResponse>> updateStatus(
            @PathVariable Long repaymentId,
            @Valid @RequestBody RepaymentStatusUpdateRequest request) {
        return ResponseEntity.ok(
                ApiResponse.success("Repayment status updated", repaymentService.updateStatus(repaymentId, request)));
    }

    /**
     * GET /api/v1/repayments/loan/{loanAccountId}/total
     * Returns the total successfully repaid amount for a loan.
     */
    @GetMapping("/loan/{loanAccountId}/total")
    public ResponseEntity<ApiResponse<BigDecimal>> getTotalRepaid(@PathVariable Long loanAccountId) {
        BigDecimal total = repaymentService.getTotalRepaidAmount(loanAccountId);
        return ResponseEntity.ok(ApiResponse.success("Total repaid amount retrieved", total));
    }
}
