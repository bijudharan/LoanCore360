package Delinquency_Collections_NPAModule.config;

import Delinquency_Collections_NPAModule.security.GatewayHeaderFilter;
import feign.RequestInterceptor;
import feign.codec.ErrorDecoder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Configuration
public class FeignClientConfig {

    @Bean
    public RequestInterceptor requestInterceptor() {
        return template -> {
            // ── Try incoming request Authorization header first ────────────
            ServletRequestAttributes attrs =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs != null) {
                String authHeader = attrs.getRequest().getHeader("Authorization");
                if (authHeader != null) {
                    template.header("Authorization", authHeader);
                    return;
                }
            }
            // ── Fallback - use token stored by GatewayHeaderFilter ────────
            String token = GatewayHeaderFilter.getCurrentToken();
            if (token != null) {
                template.header("Authorization", "Bearer " + token);
            }
        };
    }

    @Bean
    public ErrorDecoder errorDecoder() {
        return (methodKey, response) -> {
            if (response.status() == 404)
                return new feign.FeignException.NotFound(
                        "Not found", response.request(), null, null);
            return new feign.FeignException.ServiceUnavailable(
                    "Service error", response.request(), null, null);
        };
    }
}