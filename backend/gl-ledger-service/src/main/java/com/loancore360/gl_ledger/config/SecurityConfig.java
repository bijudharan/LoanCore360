package com.loancore360.gl_ledger.config;

import com.loancore360.gl_ledger.security.GatewayHeaderFilter;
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

                        // ── Actuator ──────────────────────────────────────
                        .requestMatchers("/actuator/**").permitAll()

                        // ── GL Ledger ─────────────────────────────────────
                        // OPERATIONS posts entries (system-triggered via Feign)
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/ledger/**").hasRole("OPERATIONS")

                        // ADMIN and OPERATIONS can read ledger for reconciliation
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/ledger/**").hasAnyRole("OPERATIONS", "ADMIN")

                        // ── Ledger is immutable - no PUT, PATCH, DELETE ───
                        .requestMatchers(HttpMethod.PUT,    "/api/v1/ledger/**").denyAll()
                        .requestMatchers(HttpMethod.PATCH,  "/api/v1/ledger/**").denyAll()
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/ledger/**").denyAll()

                        .anyRequest().authenticated()
                )
                .addFilterBefore(gatewayHeaderFilter,
                        UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}