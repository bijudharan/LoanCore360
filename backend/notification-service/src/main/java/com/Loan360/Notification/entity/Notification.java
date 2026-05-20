package com.Loan360.Notification.entity;

import com.Loan360.Notification.enums.NotificationCategory;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "notifications")
@Getter
@Setter
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long notificationId;

    private Long userId;
    private Long applicationId;
    private String message;

    // Explicit VARCHAR(50) so future enum additions (ACCOUNT_SECURITY,
    // future SYSTEM_BROADCAST, etc.) fit without an ALTER TABLE. Without
    // @Column(length=...) Hibernate's first ddl-auto=create picked a
    // shorter length and ddl-auto=update never widens enum columns —
    // leaving us with a "Data truncated for column 'category'" on the
    // first new value. Pin a generous length once and we don't fight
    // schema migrations every time a new category lands.
    @Enumerated(EnumType.STRING)
    @Column(length = 50, nullable = false)
    private NotificationCategory category;

    // Stored as VARCHAR. Holds whatever status tag the upstream caller
    // passed - loan-application lifecycle (APPROVED/REJECTED/DRAFT/...) or
    // loan-servicing tag (OVERDUE/NPA/...). String, not enum, so we don't
    // 400 on new tags.
    private String status;

    private boolean readStatus = false;
    private LocalDateTime createdAt = LocalDateTime.now();
}
