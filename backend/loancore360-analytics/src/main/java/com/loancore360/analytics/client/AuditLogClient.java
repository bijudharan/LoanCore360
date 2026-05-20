package com.loancore360.analytics.client;

import com.loancore360.analytics.config.FeignClientConfig;
import com.loancore360.analytics.dto.request.AuditLogRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(
        name = "identity-service",
        configuration = FeignClientConfig.class
)
public interface AuditLogClient {

    @PostMapping("/audit/log")
    void logAction(@RequestBody AuditLogRequest request);
}