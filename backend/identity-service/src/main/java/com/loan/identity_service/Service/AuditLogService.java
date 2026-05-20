package com.loan.identity_service.Service;

import com.loan.identity_service.entity.AuditLog;
import com.loan.identity_service.repository.AuditLogRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.time.temporal.ChronoUnit;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class AuditLogService {

    @Autowired
    private AuditLogRepository auditLogRepository;

    /**
     * Audit policy: only the 5 staff roles (BRANCH_OFFICER, APPROVER,
     * OPERATIONS, COLLECTIONS, ADMIN) generate audit_log rows. CUSTOMER
     * activity is intentionally NOT recorded here. The reasoning is:
     *
     *   1. The customer's loan journey is already captured by the
     *      loan_application, loan_account, repayment, and notification
     *      tables — that's the canonical record of what the customer
     *      did. The audit_log is for staff accountability ("who at
     *      the bank touched this loan?"), not for customer behaviour.
     *   2. Customers vastly outnumber staff. Auditing every customer
     *      login + page submit would balloon audit_log to millions of
     *      low-signal rows and slow the admin Audit Logs UI to a crawl.
     *   3. Compliance frameworks (RBI, SOX, PCI) require staff-action
     *      audit trails. Customer-side action trails are a separate
     *      concern, covered by the user-facing transaction history.
     *
     * This guard is enforced here defensively even though each service's
     * AuditAspect already short-circuits for CUSTOMER — so even a future
     * direct caller cannot bypass the policy by accident.
     */
    private static boolean isCustomer(String role) {
        return "CUSTOMER".equalsIgnoreCase(role);
    }

    public void logAction(Long userId, String action, String resource, HttpServletRequest request){
        String role = request.getAttribute("role") != null
                ? (String) request.getAttribute("role")
                : "UNKNOWN";
        if (isCustomer(role)) return;   // ← policy: staff-only audit

        AuditLog log=new AuditLog();
        log.setUserId(userId);
        log.setAction(action);
        log.setResource(resource);
        log.setTimestamp(LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS));
        log.setMetadata("IP: " + request.getRemoteAddr() + " | Role: " + role + " | Agent: " + request.getHeader("User-Agent"));
        auditLogRepository.save(log);
    }
    public void logLogin(Long userId, String role, HttpServletRequest request) {
        if (isCustomer(role)) return;   // ← policy: staff-only audit

        String ip = request.getRemoteAddr();
        String agent = request.getHeader("User-Agent");

        AuditLog log = new AuditLog();
        log.setUserId(userId);
        log.setAction("LOGIN");
        log.setResource("/auth/login");
        log.setTimestamp(LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS));
        log.setMetadata("IP: " + ip + " | Role: " + role + " | Agent: " + agent);

        auditLogRepository.save(log);
    }

    public void logLogout(Long userId, String role, HttpServletRequest request) {
        if (isCustomer(role)) return;   // ← policy: staff-only audit

        String ip = request.getRemoteAddr();
        String agent = request.getHeader("User-Agent");

        AuditLog log = new AuditLog();
        log.setUserId(userId);
        log.setAction("LOGOUT");
        log.setResource("/auth/logout");
        log.setTimestamp(LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS));
        log.setMetadata("IP: " + ip + " | Role: " + role + " | Agent: " + agent);

        auditLogRepository.save(log);
    }
    public List<AuditLog> getByUserId(Long userId) {
        return auditLogRepository.findByUserId(userId);
    }

    public List<AuditLog> getByAction(String action) {
        return auditLogRepository.findByAction(action);
    }
}
