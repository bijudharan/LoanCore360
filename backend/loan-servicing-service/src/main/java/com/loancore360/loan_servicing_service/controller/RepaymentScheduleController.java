package com.loancore360.loan_servicing_service.controller;

import com.loancore360.loan_servicing_service.dto.ApiResponse;
import com.loancore360.loan_servicing_service.dto.EmiGenerationRequest;
import com.loancore360.loan_servicing_service.dto.RepaymentScheduleResponse;
import com.loancore360.loan_servicing_service.dto.ScheduleStatusUpdateRequest;
import com.loancore360.loan_servicing_service.enums.ScheduleStatus;
import com.loancore360.loan_servicing_service.service.RepaymentScheduleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/schedules")
@RequiredArgsConstructor
public class RepaymentScheduleController {

    private final RepaymentScheduleService scheduleService;

    /**
     * POST /api/v1/schedules/generate
     * Generates (or re-generates) the full EMI repayment schedule for a loan account.
     */
    @PostMapping("/generate")
    public ResponseEntity<ApiResponse<List<RepaymentScheduleResponse>>> generateSchedule(
            @Valid @RequestBody EmiGenerationRequest request) {
        List<RepaymentScheduleResponse> schedule = scheduleService.generateSchedule(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("EMI schedule generated successfully", schedule));
    }

    /**
     * GET /api/v1/schedules/loan/{loanAccountId}
     * Retrieves the full repayment schedule for a given loan account.
     */
    @GetMapping("/loan/{loanAccountId}")
    public ResponseEntity<ApiResponse<List<RepaymentScheduleResponse>>> getScheduleByLoan(
            @PathVariable Long loanAccountId) {
        return ResponseEntity.ok(
                ApiResponse.success("Schedule retrieved", scheduleService.getScheduleByLoan(loanAccountId)));
    }

    /**
     * GET /api/v1/schedules/loan/{loanAccountId}/status/{status}
     * Retrieves schedule entries filtered by status for a loan.
     */
    @GetMapping("/loan/{loanAccountId}/status/{status}")
    public ResponseEntity<ApiResponse<List<RepaymentScheduleResponse>>> getScheduleByLoanAndStatus(
            @PathVariable Long loanAccountId,
            @PathVariable ScheduleStatus status) {
        return ResponseEntity.ok(
                ApiResponse.success("Schedule retrieved",
                        scheduleService.getScheduleByLoanAndStatus(loanAccountId, status)));
    }

    /**
     * GET /api/v1/schedules/{scheduleId}
     * Retrieves a single repayment schedule entry by ID.
     */
    @GetMapping("/{scheduleId}")
    public ResponseEntity<ApiResponse<RepaymentScheduleResponse>> getScheduleById(
            @PathVariable Long scheduleId) {
        return ResponseEntity.ok(
                ApiResponse.success("Schedule entry retrieved", scheduleService.getScheduleById(scheduleId)));
    }

    /**
     * PATCH /api/v1/schedules/{scheduleId}/status
     * Manually updates the status of a schedule entry (e.g., mark as PAID or OVERDUE).
     */
    @PatchMapping("/{scheduleId}/status")
    public ResponseEntity<ApiResponse<RepaymentScheduleResponse>> updateStatus(
            @PathVariable Long scheduleId,
            @Valid @RequestBody ScheduleStatusUpdateRequest request) {
        return ResponseEntity.ok(
                ApiResponse.success("Status updated", scheduleService.updateStatus(scheduleId, request)));
    }

    /**
     * POST /api/v1/schedules/mark-overdue
     * Scans all DUE installments past their due date and marks them OVERDUE.
     */
    @PostMapping("/mark-overdue")
    public ResponseEntity<ApiResponse<String>> markOverdue() {
        int count = scheduleService.markOverdueInstallments();
        return ResponseEntity.ok(ApiResponse.success(count + " installment(s) marked as OVERDUE", null));
    }

    @GetMapping("/internal/loan/{loanAccountId}")
    public List<RepaymentScheduleResponse> getScheduleInternal(
            @PathVariable Long loanAccountId) {
        return scheduleService.getScheduleByLoan(loanAccountId);
    }
}
