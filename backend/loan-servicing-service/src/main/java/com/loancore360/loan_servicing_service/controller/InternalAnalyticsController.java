package com.loancore360.loan_servicing_service.controller;

import com.loancore360.loan_servicing_service.service.ServicingAnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/servicing/internal/analytics")
@RequiredArgsConstructor
public class InternalAnalyticsController {

    private final ServicingAnalyticsService servicingAnalyticsService;

    @GetMapping("/collection-efficiency")
    public Map<String, Object> getCollectionEfficiency(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return servicingAnalyticsService.getCollectionEfficiency(from, to);
    }

    @GetMapping("/accrued-interest")
    public Map<String, Object> getAccruedInterest(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return servicingAnalyticsService.getAccruedInterest(from, to);
    }

    @GetMapping("/overdue-amounts")
    public Map<String, Object> getOverdueAmountsByLoan() {
        return servicingAnalyticsService.getOverdueAmountsByLoan();
    }

    @GetMapping("/principal-repaid-by-loan")
    public Map<String, Object> getPrincipalRepaidByLoan() {
        return servicingAnalyticsService.getPrincipalRepaidByLoan();
    }
}