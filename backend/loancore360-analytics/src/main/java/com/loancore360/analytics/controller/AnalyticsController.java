package com.loancore360.analytics.controller;

import com.loancore360.analytics.dto.response.*;
import com.loancore360.analytics.service.AnalyticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/analytics")
@Tag(name = "Analytics KPIs", description = "Endpoints for Portfolio KPIs, PAR, NPA, Disbursement and Collection analytics")
@RequiredArgsConstructor
@Slf4j
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    @GetMapping("/portfolio")
    @Operation(summary = "Get Portfolio KPIs",
               description = "Returns total active/closed/NPA loan counts, sanctioned/disbursed/outstanding amounts and average loan size")
    public ResponseEntity<ApiResponse<PortfolioKpiDto>> getPortfolioKpi() {
        log.debug("Request received: GET /api/v1/analytics/portfolio");
        PortfolioKpiDto result = analyticsService.getPortfolioKpi();
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/par")
    @Operation(summary = "Get PAR (Portfolio at Risk) KPIs",
               description = "Returns Portfolio at Risk ratios and amounts for DPD > 30, 60 and 90 days")
    public ResponseEntity<ApiResponse<ParKpiDto>> getParKpi() {
        log.debug("Request received: GET /api/v1/analytics/par");
        ParKpiDto result = analyticsService.getParKpi();
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/npa")
    @Operation(summary = "Get NPA KPIs",
               description = "Returns NPA account count, outstanding amount and NPA ratio as percentage of total portfolio")
    public ResponseEntity<ApiResponse<NpaKpiDto>> getNpaKpi() {
        log.debug("Request received: GET /api/v1/analytics/npa");
        NpaKpiDto result = analyticsService.getNpaKpi();
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/disbursement")
    @Operation(summary = "Get Disbursement KPIs",
               description = "Returns disbursement count, total and average amounts, and breakdown by mode for a date range")
    public ResponseEntity<ApiResponse<DisbursementKpiDto>> getDisbursementKpi(
            @Parameter(description = "Start date (ISO format: yyyy-MM-dd)", required = true)
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "End date (ISO format: yyyy-MM-dd)", required = true)
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        log.debug("Request received: GET /api/v1/analytics/disbursement from={} to={}", from, to);
        DisbursementKpiDto result = analyticsService.getDisbursementKpi(from, to);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/overdue")
    @Operation(summary = "Get Overdue Report",
               description = "Returns overdue accounts grouped by delinquency bucket with total overdue amounts")
    public ResponseEntity<ApiResponse<OverdueReportDto>> getOverdueReport() {
        log.debug("Request received: GET /api/v1/analytics/overdue");
        OverdueReportDto result = analyticsService.getOverdueReport();
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/collection-efficiency")
    @Operation(summary = "Get Collection Efficiency KPIs",
               description = "Returns EMI demand vs collected amount and collection efficiency percentage for a date range")
    public ResponseEntity<ApiResponse<CollectionEfficiencyDto>> getCollectionEfficiency(
            @Parameter(description = "Start date (ISO format: yyyy-MM-dd)", required = true)
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "End date (ISO format: yyyy-MM-dd)", required = true)
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        log.debug("Request received: GET /api/v1/analytics/collection-efficiency from={} to={}", from, to);
        CollectionEfficiencyDto result = analyticsService.getCollectionEfficiency(from, to);
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}
