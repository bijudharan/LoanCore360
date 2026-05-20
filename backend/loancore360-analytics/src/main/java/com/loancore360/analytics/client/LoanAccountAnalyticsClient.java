package com.loancore360.analytics.client;

import com.loancore360.analytics.config.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.util.Map;

@FeignClient(
        name = "loanaccountanddisbursement",
        configuration = FeignClientConfig.class
)
public interface LoanAccountAnalyticsClient {

    @GetMapping("/loanaccount/internal/analytics/portfolio-kpi")
    Map<String, Object> getPortfolioKpi();

    @GetMapping("/loanaccount/internal/analytics/par-kpi")
    Map<String, Object> getParKpi();

    @GetMapping("/loanaccount/internal/analytics/npa-kpi")
    Map<String, Object> getNpaKpi();

    @GetMapping("/loanaccount/internal/analytics/disbursement-kpi")
    Map<String, Object> getDisbursementKpi(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to);
}
