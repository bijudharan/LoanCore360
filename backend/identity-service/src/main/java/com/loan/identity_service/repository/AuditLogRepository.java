package com.loan.identity_service.repository;

import com.loan.identity_service.entity.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;

public interface AuditLogRepository extends JpaRepository<AuditLog,Long> {
    List<AuditLog> findByUserId(Long userId);
    List<AuditLog> findByAction(String action);
    List<AuditLog> findByTimestampBetween(LocalDateTime from, LocalDateTime to);
    List<AuditLog> findByUserIdAndTimestampBetween(Long userId,
                                                   LocalDateTime from,
                                                   LocalDateTime to);
    Page<AuditLog> findByAction(String action, Pageable pageable); // for large data
}