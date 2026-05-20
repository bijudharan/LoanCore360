package com.loan.identity_service.Controller;

import com.loan.identity_service.Service.AuditLogService;
import com.loan.identity_service.dto.AuditLogRequest;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/audit")
public class AuditLogController {

    private final AuditLogService auditLogService;

    public AuditLogController(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    // Called by other microservices via Feign for every audited action across
    // the system. The originating user's role is irrelevant - what matters is
    // that the call carries a valid JWT (so we know whose action this is). The
    // previous role allow-list excluded CUSTOMER, which meant every customer
    // action was silently dropped from the audit trail.
    @PostMapping("/log")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> log(@RequestBody AuditLogRequest request,
                                    HttpServletRequest httpRequest) {
        auditLogService.logAction(
                request.getUserId(),
                request.getAction(),
                request.getResource(),
                httpRequest
        );
        return ResponseEntity.ok().build();
    }

    // Admin can query audit logs by userId
    @GetMapping("/user/{userId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> getByUser(@PathVariable Long userId) {
        return ResponseEntity.ok(auditLogService.getByUserId(userId));
    }

    // Admin can query by action type
    @GetMapping("/action/{action}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> getByAction(@PathVariable String action) {
        return ResponseEntity.ok(auditLogService.getByAction(action));
    }
}