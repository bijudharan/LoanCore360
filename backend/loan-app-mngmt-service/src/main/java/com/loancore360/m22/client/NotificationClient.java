package com.loancore360.m22.client;

import com.loancore360.m22.dto.request.NotificationRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "notification-service")
public interface NotificationClient {

    @PostMapping("/notifications/internal")
    ResponseEntity<Void> sendNotification(@RequestBody NotificationRequest request);
}