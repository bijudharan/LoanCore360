package com.loancore360.loan_servicing_service.controller;

import com.loancore360.loan_servicing_service.dto.ApiResponse;
import com.loancore360.loan_servicing_service.dto.InterestAccrualRequest;
import com.loancore360.loan_servicing_service.dto.InterestAccrualResponse;
import com.loancore360.loan_servicing_service.service.InterestAccrualService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/accruals")
@RequiredArgsConstructor
public class InterestAccrualController {

    private final InterestAccrualService accrualService;

    /**
     * POST /api/v1/accruals
     * Records an interest accrual entry for a loan account period.
     */
    @PostMapping
    public ResponseEntity<ApiResponse<InterestAccrualResponse>> recordAccrual(
            @Valid @RequestBody InterestAccrualRequest request) {
        InterestAccrualResponse response = accrualService.recordAccrual(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Interest accrual recorded successfully", response));
    }

    /**
     * GET /api/v1/accruals/loan/{loanAccountId}
     * Lists all interest accrual records for a loan account.
     */
    @GetMapping("/loan/{loanAccountId}")
    public ResponseEntity<ApiResponse<List<InterestAccrualResponse>>> getAccrualsByLoan(
            @PathVariable Long loanAccountId) {
        return ResponseEntity.ok(
                ApiResponse.success("Accruals retrieved", accrualService.getAccrualsByLoan(loanAccountId)));
    }

    /**
     * GET /api/v1/accruals/{accrualId}
     * Retrieves a specific accrual entry by ID.
     */
    @GetMapping("/{accrualId}")
    public ResponseEntity<ApiResponse<InterestAccrualResponse>> getAccrualById(@PathVariable Long accrualId) {
        return ResponseEntity.ok(
                ApiResponse.success("Accrual retrieved", accrualService.getAccrualById(accrualId)));
    }

    /**
     * GET /api/v1/accruals/loan/{loanAccountId}/total
     * Returns the total accrued interest for a loan.
     */
    @GetMapping("/loan/{loanAccountId}/total")
    public ResponseEntity<ApiResponse<BigDecimal>> getTotalAccruedInterest(@PathVariable Long loanAccountId) {
        BigDecimal total = accrualService.getTotalAccruedInterest(loanAccountId);
        return ResponseEntity.ok(ApiResponse.success("Total accrued interest retrieved", total));
    }

    /**
     * DELETE /api/v1/accruals/{accrualId}
     * Deletes an accrual entry (adjustment/correction use case).
     */
    @DeleteMapping("/{accrualId}")
    public ResponseEntity<ApiResponse<Void>> deleteAccrual(@PathVariable Long accrualId) {
        accrualService.deleteAccrual(accrualId);
        return ResponseEntity.ok(ApiResponse.success("Accrual deleted successfully", null));
    }
}
