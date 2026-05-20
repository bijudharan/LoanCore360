package Delinquency_Collections_NPAModule.client;

import Delinquency_Collections_NPAModule.config.FeignClientConfig;
import Delinquency_Collections_NPAModule.dto.AuditLogRequest;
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