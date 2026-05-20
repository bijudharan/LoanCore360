package com.loancore360.analytics.client;

import com.loancore360.analytics.config.FeignClientConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.Map;

@FeignClient(
        name = "delinquency-collections-npamodule",
        configuration = FeignClientConfig.class
)
public interface DelinquencyAnalyticsClient {

    @GetMapping("/api/collections/internal/analytics/overdue-report")
    Map<String, Object> getOverdueReport();
}