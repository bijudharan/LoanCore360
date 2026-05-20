package com.loancore360.analytics.config;

import com.loancore360.analytics.security.GatewayHeaderFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final GatewayHeaderFilter gatewayHeaderFilter;

    public SecurityConfig(GatewayHeaderFilter gatewayHeaderFilter) {
        this.gatewayHeaderFilter = gatewayHeaderFilter;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(
                        SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth

                        // ── Swagger / OpenAPI ──────────────────────────────
                        .requestMatchers(
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/api-docs/**",
                                "/v3/api-docs/**"
                        ).permitAll()

                        // ── Actuator ───────────────────────────────────────
                        .requestMatchers("/actuator/**").permitAll()

                        // ── Analytics KPIs - ADMIN only ────────────────────
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/analytics/**").hasRole("ADMIN")

                        // ── Reports - ADMIN only ───────────────────────────
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/reports/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/reports/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE,
                                "/api/v1/reports/**").hasRole("ADMIN")

                        // ── Everything else authenticated ──────────────────
                        .anyRequest().authenticated()
                )
                .addFilterBefore(gatewayHeaderFilter,
                        UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}