package com.loanAccountandDisbursement.client;

import com.loanAccountandDisbursement.config.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

// Feign client to delinquency-collection-npa-service. Lets the loan account
// service ask the collections service which loans are at DPD > N without
// joining cross-schema to the delinquency_records table.
@FeignClient(
        name = "delinquency-collections-npamodule",
        configuration = FeignClientConfig.class
)
public interface DelinquencyAnalyticsClient {

    @GetMapping("/api/collections/internal/analytics/loan-ids-by-dpd")
    List<Long> getLoanAccountIdsByDpdGreaterThan(@RequestParam("dpd") int dpd);
}
