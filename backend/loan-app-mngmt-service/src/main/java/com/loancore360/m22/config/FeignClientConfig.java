package com.loancore360.m22.config;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Forwards the inbound JWT to every outbound Feign call so downstream
 * services (notification-service, identity-service, product-service, etc.)
 * see the original user's identity.
 *
 * X-User-Id / X-Role / X-Username headers are NOT forwarded - those are
 * gateway-injected on user-facing inbound traffic only. Service-to-service
 * traffic must carry the user's JWT, which the downstream's
 * GatewayHeaderFilter will parse to reconstruct the same SecurityContext.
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
