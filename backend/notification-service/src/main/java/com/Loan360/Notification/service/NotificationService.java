package com.Loan360.Notification.service;

import com.Loan360.Notification.dto.NotificationRequest;
import com.Loan360.Notification.dto.NotificationResponse;
import com.Loan360.Notification.entity.Notification;
import com.Loan360.Notification.exception.ResourceNotFoundException;
import com.Loan360.Notification.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final NotificationRepository repository;

    public NotificationResponse createNotification(NotificationRequest request) {

        Notification notification = new Notification();
        notification.setUserId(request.userId());
        notification.setApplicationId(request.applicationId());
        notification.setMessage(request.message());
        notification.setCategory(request.category());
        notification.setStatus(request.status());

        Notification saved = repository.save(notification);

        log.info(
                "Notification created userId={} applicationId={} category={} status={}",
                saved.getUserId(),
                saved.getApplicationId(),
                saved.getCategory(),
                saved.getStatus()
        );

        return toResponse(saved);
    }

    public List<NotificationResponse> getUserNotifications(Long userId,
                                                           Long requestingUserId, String requestingRole) {
        // CUSTOMER can only view their own notifications
        if ("CUSTOMER".equals(requestingRole)
                && !userId.equals(requestingUserId)) {
            throw new RuntimeException(
                    "You can only view your own notifications");
        }
        return repository.findByUserId(userId)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public NotificationResponse markAsRead(Long notificationId, Long requestingUserId, String requestingRole) {
        Notification notification = repository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Notification not found: " + notificationId));

        // CUSTOMER can only mark their own notifications as read
        if ("CUSTOMER".equals(requestingRole)
                && !notification.getUserId().equals(requestingUserId)) {
            throw new RuntimeException("You can only mark your own notifications as read");
        }

        notification.setReadStatus(true);
        return toResponse(repository.save(notification));
    }

    @org.springframework.transaction.annotation.Transactional
    public void deleteNotification(Long notificationId, Long requestingUserId, String requestingRole) {
        Notification notification = repository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Notification not found: " + notificationId));

        // CUSTOMER can only delete their own notifications
        if ("CUSTOMER".equals(requestingRole)
                && !notification.getUserId().equals(requestingUserId)) {
            throw new RuntimeException("You can only delete your own notifications");
        }

        repository.delete(notification);
        log.info("Notification {} deleted by userId={} role={}",
                notificationId, requestingUserId, requestingRole);
    }

    @org.springframework.transaction.annotation.Transactional
    public long deleteAllForUser(Long userId, Long requestingUserId, String requestingRole) {
        // CUSTOMER can only clear their own notifications
        if ("CUSTOMER".equals(requestingRole)
                && !userId.equals(requestingUserId)) {
            throw new RuntimeException("You can only clear your own notifications");
        }
        long count = repository.deleteByUserId(userId);
        log.info("Cleared {} notifications for userId={} (by userId={} role={})",
                count, userId, requestingUserId, requestingRole);
        return count;
    }

    private NotificationResponse toResponse(Notification n) {
        return new NotificationResponse(
                n.getNotificationId(),
                n.getUserId(),
                n.getApplicationId(),
                n.getMessage(),
                n.getCategory(),
                n.getStatus(),
                n.isReadStatus(),
                n.getCreatedAt()
        );
    }
}