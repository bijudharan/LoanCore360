package com.Loan360.Notification.service;

import com.Loan360.Notification.dto.NotificationRequest;
import com.Loan360.Notification.dto.NotificationResponse;
import com.Loan360.Notification.entity.Notification;
import com.Loan360.Notification.enums.NotificationCategory;
import com.Loan360.Notification.exception.ResourceNotFoundException;
import com.Loan360.Notification.repository.NotificationRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for NotificationService — focused on the role-based access
 * rules (CUSTOMER can only see / mark / delete their OWN notifications)
 * and the nullable-applicationId path used by ACCOUNT_SECURITY events.
 */
@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock private NotificationRepository repository;
    @InjectMocks private NotificationService service;

    // ─────────────────────────────────────────────────────────────────
    // createNotification()
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("createNotification() accepts null applicationId (ACCOUNT_SECURITY event)")
    void create_acceptsNullApplicationId() {
        NotificationRequest req = new NotificationRequest(
                2L,
                null,                                  // ← password-reset events have no related app
                "Your password was reset",
                NotificationCategory.ACCOUNT_SECURITY,
                "PASSWORD_RESET_BY_ADMIN"
        );

        when(repository.save(any(Notification.class))).thenAnswer(inv -> {
            Notification n = inv.getArgument(0);
            n.setNotificationId(101L);
            return n;
        });

        NotificationResponse resp = service.createNotification(req);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(repository).save(captor.capture());
        Notification saved = captor.getValue();
        assertEquals(2L, saved.getUserId());
        assertNull(saved.getApplicationId(),
                "applicationId must remain null end-to-end for account-security events");
        assertEquals(NotificationCategory.ACCOUNT_SECURITY, saved.getCategory());
        assertEquals(101L, resp.notificationId());
    }

    @Test
    @DisplayName("createNotification() persists a loan-flow notification with its applicationId")
    void create_persistsLoanFlowNotification() {
        NotificationRequest req = new NotificationRequest(
                5L, 42L,
                "Your application has been approved",
                NotificationCategory.APPLICATION_STATUS,
                "APPROVED"
        );
        when(repository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));

        service.createNotification(req);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(repository).save(captor.capture());
        assertEquals(42L, captor.getValue().getApplicationId());
        assertEquals("APPROVED", captor.getValue().getStatus());
    }

    // ─────────────────────────────────────────────────────────────────
    // getUserNotifications() — role-based access
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getUserNotifications() forbids CUSTOMER from viewing another user's feed")
    void getUserNotifications_customerViewingOther_throws() {
        // requestingUser (CUSTOMER, id=10) tries to read notifications of userId=20
        assertThrows(RuntimeException.class,
                () -> service.getUserNotifications(20L, 10L, "CUSTOMER"));
        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("getUserNotifications() lets a CUSTOMER view their own feed")
    void getUserNotifications_customerViewingSelf_allowed() {
        when(repository.findByUserId(10L)).thenReturn(List.of(makeNotification(1L, 10L)));

        List<NotificationResponse> result =
                service.getUserNotifications(10L, 10L, "CUSTOMER");

        assertEquals(1, result.size());
        verify(repository).findByUserId(10L);
    }

    @Test
    @DisplayName("getUserNotifications() lets ADMIN view any user's feed")
    void getUserNotifications_adminViewingAnyone_allowed() {
        when(repository.findByUserId(20L)).thenReturn(List.of());
        assertDoesNotThrow(() -> service.getUserNotifications(20L, 1L, "ADMIN"));
        verify(repository).findByUserId(20L);
    }

    // ─────────────────────────────────────────────────────────────────
    // markAsRead() — role-based access
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("markAsRead() flips readStatus to true")
    void markAsRead_flipsFlag() {
        Notification n = makeNotification(5L, 10L);
        n.setReadStatus(false);
        when(repository.findById(5L)).thenReturn(Optional.of(n));
        when(repository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));

        NotificationResponse resp = service.markAsRead(5L, 10L, "CUSTOMER");

        assertTrue(resp.readStatus());
        verify(repository).save(n);
    }

    @Test
    @DisplayName("markAsRead() forbids a CUSTOMER from marking someone else's notification read")
    void markAsRead_customerOnOtherUserNotification_throws() {
        Notification n = makeNotification(5L, 99L);
        when(repository.findById(5L)).thenReturn(Optional.of(n));

        assertThrows(RuntimeException.class,
                () -> service.markAsRead(5L, 10L, "CUSTOMER"));
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("markAsRead() throws ResourceNotFoundException when the notification is missing")
    void markAsRead_missing_throws() {
        when(repository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,
                () -> service.markAsRead(999L, 1L, "ADMIN"));
    }

    // ─────────────────────────────────────────────────────────────────
    // deleteNotification() — role-based access
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("deleteNotification() removes the row for the owner")
    void delete_owner_succeeds() {
        Notification n = makeNotification(5L, 10L);
        when(repository.findById(5L)).thenReturn(Optional.of(n));

        service.deleteNotification(5L, 10L, "CUSTOMER");

        verify(repository).delete(n);
    }

    @Test
    @DisplayName("deleteNotification() forbids a CUSTOMER from deleting another user's row")
    void delete_customerOnOtherUserNotification_throws() {
        Notification n = makeNotification(5L, 99L);
        when(repository.findById(5L)).thenReturn(Optional.of(n));

        assertThrows(RuntimeException.class,
                () -> service.deleteNotification(5L, 10L, "CUSTOMER"));
        verify(repository, never()).delete(any());
    }

    // ─────────────────────────────────────────────────────────────────
    // deleteAllForUser() — role-based access
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("deleteAllForUser() returns the count from the repository")
    void deleteAll_returnsCount() {
        when(repository.deleteByUserId(10L)).thenReturn(3L);

        long deleted = service.deleteAllForUser(10L, 10L, "CUSTOMER");

        assertEquals(3L, deleted);
    }

    @Test
    @DisplayName("deleteAllForUser() forbids a CUSTOMER from clearing another user's feed")
    void deleteAll_customerOnOther_throws() {
        assertThrows(RuntimeException.class,
                () -> service.deleteAllForUser(20L, 10L, "CUSTOMER"));
        verify(repository, never()).deleteByUserId(any());
    }

    // ─────────────────────────────────────────────────────────────────
    // helper
    // ─────────────────────────────────────────────────────────────────

    private Notification makeNotification(Long id, Long userId) {
        Notification n = new Notification();
        n.setNotificationId(id);
        n.setUserId(userId);
        n.setApplicationId(null);
        n.setCategory(NotificationCategory.APPLICATION_STATUS);
        n.setStatus("APPROVED");
        n.setMessage("test");
        return n;
    }
}
