package com.loanAccountandDisbursement.controller;

import com.loanAccountandDisbursement.service.LoanAnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/loanaccount/internal/analytics")
@RequiredArgsConstructor
public class AnalyticsInternalController {

    private final LoanAnalyticsService loanAnalyticsService;

    @GetMapping("/portfolio-kpi")
    public Map<String, Object> getPortfolioKpi() {
        return loanAnalyticsService.getPortfolioKpi();
    }

    @GetMapping("/par-kpi")
    public Map<String, Object> getParKpi() {
        return loanAnalyticsService.getParKpi();
    }

    @GetMapping("/npa-kpi")
    public Map<String, Object> getNpaKpi() {
        return loanAnalyticsService.getNpaKpi();
    }

    @GetMapping("/disbursement-kpi")
    public Map<String, Object> getDisbursementKpi(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return loanAnalyticsService.getDisbursementKpi(from, to);
    }
}