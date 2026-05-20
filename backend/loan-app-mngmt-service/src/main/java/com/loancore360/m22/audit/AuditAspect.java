package com.loancore360.m22.audit;

import com.loancore360.m22.client.AuditLogClient;
import com.loancore360.m22.dto.request.AuditLogRequest;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Aspect
@Component
@Slf4j
public class AuditAspect {

    private final AuditLogClient auditLogClient;

    public AuditAspect(AuditLogClient auditLogClient) {
        this.auditLogClient = auditLogClient;
    }

    @AfterReturning(
            pointcut = "execution(* com.loancore360.m22.controller.*.*(..)) " +
                    "&& !execution(* com.loancore360.m22.controller.LoanApplicationController.getApplicationInternal(..)) " +
                    "&& !execution(* com.loancore360.m22.controller.LoanApplicationController.updateApplicationStatusInternal(..))"
    )
    public void audit(JoinPoint joinPoint) {
        try {
            ServletRequestAttributes attrs =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs == null) return;

            HttpServletRequest request = attrs.getRequest();

            // ✅ Read from gateway-forwarded headers - no JWT parsing needed
            String userIdHeader = request.getHeader("X-User-Id");
            if (userIdHeader == null) return;

            String resource = request.getRequestURI();
            String method   = request.getMethod();

            // Skip internal endpoints - service-to-service plumbing called
            // by appraisal-service / loan-account-and-disburse-service /
            // delinquency-collection-npa-service via Feign. Not user actions.
            if (resource != null && resource.contains("/internal/")) return;
            // Skip read-only navigation. Only mutations are user actions.
            if ("GET".equalsIgnoreCase(method)) return;

            Long userId = Long.parseLong(userIdHeader);
            String role = request.getHeader("X-Role");
            // Audit policy: only the 5 staff roles. CUSTOMER activity is
            // intentionally NOT recorded — see AuditLogService docstring.
            if ("CUSTOMER".equalsIgnoreCase(role)) return;
            String action = joinPoint.getSignature().getName().toUpperCase();
            String ip = request.getRemoteAddr();

            auditLogClient.logAction(new AuditLogRequest(
                    userId,
                    action,
                    resource,
                    "IP: " + ip + " | Role: " + role
            ));

        } catch (Exception e) {
            log.error("Audit failed: {}", e.getMessage());
        }
    }
}