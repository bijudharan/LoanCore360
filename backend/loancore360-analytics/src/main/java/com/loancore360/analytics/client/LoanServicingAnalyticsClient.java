package com.loancore360.analytics.client;

import com.loancore360.analytics.config.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.util.Map;

@FeignClient(
        name = "loan-servicing-service",
        configuration = FeignClientConfig.class
)
public interface LoanServicingAnalyticsClient {

    @GetMapping("/api/v1/servicing/internal/analytics/collection-efficiency")
    Map<String, Object> getCollectionEfficiency(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to);

    @GetMapping("/api/v1/servicing/internal/analytics/accrued-interest")
    Map<String, Object> getAccruedInterest(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to);
    @GetMapping("/api/v1/servicing/internal/analytics/overdue-amounts")
    Map<String, Object> getOverdueAmountsByLoan();
}