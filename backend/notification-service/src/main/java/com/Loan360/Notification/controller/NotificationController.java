package com.Loan360.Notification.controller;

import com.Loan360.Notification.dto.NotificationRequest;
import com.Loan360.Notification.dto.NotificationResponse;
import com.Loan360.Notification.service.NotificationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService service;

    @PostMapping("/notifications/internal")
    public ResponseEntity<NotificationResponse> createNotification(
            @Valid @RequestBody NotificationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.createNotification(request));
    }

    @GetMapping("/notifications/user/{userId}")
    public ResponseEntity<List<NotificationResponse>> getUserNotifications(
            @PathVariable Long userId,
            HttpServletRequest request) {
        Long requestingUserId = (Long) request.getAttribute("userId");
        String role = (String) request.getAttribute("role");
        return ResponseEntity.ok(
                service.getUserNotifications(userId, requestingUserId, role));
    }

    @PutMapping("/notifications/{notificationId}/read")
    public ResponseEntity<NotificationResponse> markAsRead(
            @PathVariable Long notificationId,
            HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        String role = (String) request.getAttribute("role");
        return ResponseEntity.ok(service.markAsRead(notificationId, userId, role));
    }

    @DeleteMapping("/notifications/{notificationId}")
    public ResponseEntity<Void> deleteNotification(
            @PathVariable Long notificationId,
            HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        String role = (String) request.getAttribute("role");
        service.deleteNotification(notificationId, userId, role);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/notifications/user/{userId}")
    public ResponseEntity<java.util.Map<String, Long>> deleteAllForUser(
            @PathVariable Long userId,
            HttpServletRequest request) {
        Long requestingUserId = (Long) request.getAttribute("userId");
        String role = (String) request.getAttribute("role");
        long deleted = service.deleteAllForUser(userId, requestingUserId, role);
        return ResponseEntity.ok(java.util.Map.of("deleted", deleted));
    }
}