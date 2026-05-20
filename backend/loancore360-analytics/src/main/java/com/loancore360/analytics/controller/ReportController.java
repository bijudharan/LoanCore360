package com.loancore360.analytics.controller;

import com.loancore360.analytics.dto.request.ReportRequestDto;
import com.loancore360.analytics.dto.response.ApiResponse;
import com.loancore360.analytics.dto.response.LoanReportDto;
import com.loancore360.analytics.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/reports")
@Tag(name = "Loan Reports", description = "Endpoints for generating, retrieving and managing loan analytics reports")
@RequiredArgsConstructor
@Slf4j
public class ReportController {

    private final ReportService reportService;

    @PostMapping("/generate")
    @Operation(summary = "Generate and Save a Report",
               description = "Computes the requested analytics report and persists it with metadata")
    public ResponseEntity<ApiResponse<LoanReportDto>> generateReport(
            @Valid @RequestBody ReportRequestDto request) {
        log.debug("Request received: POST /api/v1/reports/generate - type: {}, scope: {}",
                request.getReportType(), request.getScope());
        LoanReportDto result = reportService.generateAndSaveReport(request);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success(result));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get Report by ID",
               description = "Retrieves a saved report by its unique identifier")
    public ResponseEntity<ApiResponse<LoanReportDto>> getReportById(
            @Parameter(description = "Report ID", required = true)
            @PathVariable Long id) {
        log.debug("Request received: GET /api/v1/reports/{}", id);
        LoanReportDto result = reportService.getReportById(id);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/")
    @Operation(summary = "Get All Reports (Paginated)",
               description = "Returns a paginated list of all saved reports")
    public ResponseEntity<ApiResponse<Page<LoanReportDto>>> getAllReports(
            @Parameter(description = "Page number (0-based)") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size") @RequestParam(defaultValue = "20") int size) {
        log.debug("Request received: GET /api/v1/reports/ page={} size={}", page, size);
        Pageable pageable = PageRequest.of(page, size);
        Page<LoanReportDto> result = reportService.getAllReports(pageable);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/scope/{scope}")
    @Operation(summary = "Get Reports by Scope",
               description = "Returns all saved reports for a specific scope (BRANCH, PRODUCT, PERIOD, OVERALL)")
    public ResponseEntity<ApiResponse<List<LoanReportDto>>> getReportsByScope(
            @Parameter(description = "Report scope (BRANCH, PRODUCT, PERIOD, OVERALL)", required = true)
            @PathVariable String scope) {
        log.debug("Request received: GET /api/v1/reports/scope/{}", scope);
        List<LoanReportDto> result = reportService.getReportsByScope(scope);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/type/{type}")
    @Operation(summary = "Get Reports by Type",
               description = "Returns all saved reports for a specific type (PORTFOLIO, PAR, NPA, DISBURSEMENT, OVERDUE, COLLECTION_EFFICIENCY)")
    public ResponseEntity<ApiResponse<List<LoanReportDto>>> getReportsByType(
            @Parameter(description = "Report type (PORTFOLIO, PAR, NPA, DISBURSEMENT, OVERDUE, COLLECTION_EFFICIENCY)", required = true)
            @PathVariable String type) {
        log.debug("Request received: GET /api/v1/reports/type/{}", type);
        List<LoanReportDto> result = reportService.getReportsByType(type);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete Report by ID",
               description = "Permanently deletes a saved report by its unique identifier")
    public ResponseEntity<Void> deleteReport(
            @Parameter(description = "Report ID", required = true)
            @PathVariable Long id) {
        log.debug("Request received: DELETE /api/v1/reports/{}", id);
        reportService.deleteReport(id);
        return ResponseEntity.noContent().build();
    }
}
