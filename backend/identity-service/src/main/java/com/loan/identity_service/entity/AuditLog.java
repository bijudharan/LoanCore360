package com.loan.identity_service.entity;


import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

@Entity
@Table(name="audit_logs")
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long auditId;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false, length = 100)
    private String action;

    @Column(length = 255)
    private String resource;            // ← was always null before, now always set

    @Column(nullable = false)
    @JsonFormat(pattern = "yyyy-MM-dd - HH:mm:ss.SS")
    private LocalDateTime timestamp;

    @Column(columnDefinition = "TEXT")
    private String metadata;            // IP | Role | User-Agent

    public AuditLog(){}

    public AuditLog(Long auditId, Long userId, String action, String resource, LocalDateTime timestamp, String metadata) {
        this.auditId = auditId;
        this.userId = userId;
        this.action = action;
        this.resource = resource;
        this.timestamp = timestamp;
        this.metadata = metadata;
    }

    public String getMetadata() {
        return metadata;
    }

    public void setMetadata(String metadata) {
        this.metadata = metadata;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }

    public String getResource() {
        return resource;
    }

    public void setResource(String resource) {
        this.resource = resource;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getAuditId() {
        return auditId;
    }

    public void setAuditId(Long auditId) {
        this.auditId = auditId;
    }
}