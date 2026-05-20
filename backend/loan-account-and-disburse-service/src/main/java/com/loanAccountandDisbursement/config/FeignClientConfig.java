package com.loanAccountandDisbursement.config;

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
            ServletRequestAttributes attrs =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();

            if (attrs != null) {
                String authHeader = attrs.getRequest().getHeader("Authorization");
                if (authHeader != null) {
                    template.header("Authorization", authHeader);
                }
            }
        };
    }

    @Bean
    public ErrorDecoder errorDecoder() {
        return (methodKey, response) -> {
            if (response.status() == 404 || response.status() == 422) {
                return new feign.FeignException.NotFound(
                        "Not found", response.request(), null, null);
            }
            if (response.status() == 400) {
                return new feign.FeignException.BadRequest(
                        "Bad request", response.request(), null, null);
            }
            return new feign.FeignException.ServiceUnavailable(
                    "Service error", response.request(), null, null);
        };
    }
}