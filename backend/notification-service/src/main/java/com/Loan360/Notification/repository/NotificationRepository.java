package com.Loan360.Notification.repository;


import com.Loan360.Notification.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
        List<Notification> findByUserId(Long userId);

        @org.springframework.transaction.annotation.Transactional
        @org.springframework.data.jpa.repository.Modifying
        long deleteByUserId(Long userId);
    }

