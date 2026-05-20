package com.loancore360.loan_servicing_service.client;

import com.loancore360.loan_servicing_service.config.FeignClientConfig;
import com.loancore360.loan_servicing_service.dto.AuditLogRequest;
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
