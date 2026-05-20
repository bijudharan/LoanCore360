package com.loan.identity_service.config;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Forwards the inbound JWT to every outbound Feign call so downstream
 * services (notification-service in particular) see the original
 * caller's identity. Matches the pattern used by the other services in
 * this codebase. X-User-Id / X-Role / X-Username are NOT forwarded —
 * those are gateway-injected on user-facing inbound traffic only, and
 * the downstream service's GatewayHeaderFilter will reparse the JWT.
 */
@Configuration
public class FeignClientConfig implements RequestInterceptor {

    @Override
    public void apply(RequestTemplate template) {
        ServletRequestAttributes attrs =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();

        if (attrs != null) {
            String authHeader = attrs.getRequest().getHeader("Authorization");
            if (authHeader != null) {
                template.header("Authorization", authHeader);
            }
        }
    }
}
