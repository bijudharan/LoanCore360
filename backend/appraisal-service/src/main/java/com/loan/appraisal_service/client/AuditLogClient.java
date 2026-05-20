package com.loan.appraisal_service.client;

import com.loan.appraisal_service.config.FeignClientConfig;
import com.loan.appraisal_service.dto.AuditLogRequest;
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