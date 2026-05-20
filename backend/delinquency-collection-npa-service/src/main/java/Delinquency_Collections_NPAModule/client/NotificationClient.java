package Delinquency_Collections_NPAModule.client;

import Delinquency_Collections_NPAModule.config.FeignClientConfig;
import Delinquency_Collections_NPAModule.dto.NotificationRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Feign client to notification-service. Same Eureka name + same internal
 * POST contract as the one in loan-account-and-disburse-service - keeping
 * them parallel so notification-service only has to expose one endpoint
 * for every upstream caller.
 */
@FeignClient(
        name = "notification-service",
        configuration = FeignClientConfig.class
)
public interface NotificationClient {

    @PostMapping("/notifications/internal")
    ResponseEntity<Void> sendNotification(@RequestBody NotificationRequest request);
}
