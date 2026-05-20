package com.loan.identity_service.client;

import com.loan.identity_service.dto.NotificationRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Feign client for posting notifications to notification-service.
 * Used when admin resets another user's password — the affected user
 * needs to know their credentials changed so they can react if it
 * wasn't expected.
 *
 * Service-to-service auth: the FeignClientConfig in this module
 * forwards the inbound caller's JWT, which notification-service then
 * validates via its GatewayHeaderFilter.
 */
@FeignClient(name = "notification-service")
public interface NotificationClient {

    @PostMapping("/notifications/internal")
    void sendNotification(@RequestBody NotificationRequest request);
}
