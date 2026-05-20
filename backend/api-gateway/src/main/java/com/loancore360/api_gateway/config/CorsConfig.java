package com.loancore360.api_gateway.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsWebFilter;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

/**
 * CORS configuration for the api-gateway.
 *
 * Allows the React frontend (and any other configured origin) to call the gateway
 * cross-origin. Without this, browsers reject every API call from http://localhost:3000
 * to http://localhost:8888 with a CORS preflight failure.
 *
 * Allowed origins are configurable via the property:
 *     cors.allowed-origins=http://localhost:3000,http://localhost:5173
 *
 * Defaults to localhost:3000 (Create React App) and localhost:5173 (Vite) for dev.
 * In production, set this to the real frontend URL(s) via env var:
 *     CORS_ALLOWED_ORIGINS=https://app.loancore360.com
 */
@Configuration
public class CorsConfig {

    @Value("${cors.allowed-origins:http://localhost:3000,http://localhost:5173}")
    private String allowedOrigins;

    @Bean
    public CorsWebFilter corsWebFilter() {
        CorsConfiguration config = new CorsConfiguration();

        // Origins
        List<String> origins = Arrays.asList(allowedOrigins.split("\\s*,\\s*"));
        config.setAllowedOrigins(origins);

        // Methods - everything REST-ish, plus OPTIONS for the preflight itself
        config.setAllowedMethods(Arrays.asList(
                HttpMethod.GET.name(),
                HttpMethod.POST.name(),
                HttpMethod.PUT.name(),
                HttpMethod.PATCH.name(),
                HttpMethod.DELETE.name(),
                HttpMethod.OPTIONS.name()
        ));

        // Headers - accept anything the browser wants to send, including Authorization (JWT)
        config.setAllowedHeaders(List.of("*"));

        // Let the browser read the Authorization header back if we ever echo it
        config.setExposedHeaders(List.of("Authorization"));

        // Allow cookies / Authorization header to be sent on cross-origin requests
        config.setAllowCredentials(true);

        // Cache the preflight result for 1 hour so the browser doesn't re-ask on every call
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);

        return new CorsWebFilter(source);
    }
}
