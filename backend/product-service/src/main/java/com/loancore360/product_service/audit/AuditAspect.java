package com.loancore360.product_service.audit;

import com.loancore360.product_service.client.AuditLogClient;
import com.loancore360.product_service.dto.request.AuditLogRequest;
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
            pointcut = "execution(* com.loancore360.product_service.controller.*.*(..))"
    )
    public void audit(JoinPoint joinPoint) {
        try {
            ServletRequestAttributes attrs =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();

            if (attrs == null) return;

            HttpServletRequest request = attrs.getRequest();
            Long userId = (Long) request.getAttribute("userId");

            if (userId == null) return;

            String resource = request.getRequestURI();
            String method   = request.getMethod();

            // Skip internal endpoints - service-to-service plumbing.
            if (resource != null && resource.contains("/internal/")) return;
            // Skip read-only navigation. Listing products, fetching the
            // current interest rule etc. are page loads, not user actions.
            // Admin product/rule/charge mutations (POST/PUT/PATCH/DELETE)
            // still get audited.
            if ("GET".equalsIgnoreCase(method)) return;

            String action   = joinPoint.getSignature().getName().toUpperCase();
            String ip       = request.getRemoteAddr();
            String role     = (String) request.getAttribute("role");
            // Audit policy: only the 5 staff roles. CUSTOMER activity is
            // intentionally NOT recorded — see AuditLogService docstring.
            if ("CUSTOMER".equalsIgnoreCase(role)) return;

            auditLogClient.logAction(new AuditLogRequest(
                    userId,
                    action,
                    resource,
                    "IP: " + ip + " | Role: " + role
            ));

        } catch (Exception e) {
            log.error("Audit failed for action: {} - {}",
                    joinPoint.getSignature().getName(), e.getMessage());
        }
    }
}