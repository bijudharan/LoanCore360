package com.loancore360.loan_servicing_service.config;

import com.loancore360.loan_servicing_service.security.GatewayHeaderFilter;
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
                        .requestMatchers("/actuator/**").permitAll()
                        .requestMatchers("/api/v1/schedules/internal/**").authenticated()
                        .requestMatchers("/api/v1/servicing/internal/**").authenticated()

                        // ── Mark overdue - OPERATIONS + ADMIN ─────────────
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/schedules/mark-overdue")
                        .hasAnyRole("OPERATIONS", "ADMIN")

                        // ── Repayments ────────────────────────────────────
                        // Writes (record / amend) are OPERATIONS only. Customers
                        // never self-record repayments - payments arrive via
                        // bank channels and Operations posts them.
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/repayments/**").hasRole("OPERATIONS")
                        .requestMatchers(HttpMethod.PATCH,
                                "/api/v1/repayments/**").hasRole("OPERATIONS")
                        // Read of repayment HISTORY for a single loan - customer
                        // sees their own. Service-layer ownership check is a
                        // known gap (documented). Narrower matcher must come
                        // first so it wins over the broader GET rule below.
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/repayments/loan/**").hasAnyRole("OPERATIONS", "ADMIN", "CUSTOMER")
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/repayments/**").hasRole("OPERATIONS")

                        // ── Repayment Schedule ────────────────────────────
                        // Writes are OPERATIONS only. Schedule is generated
                        // server-side on disbursement automatically; the
                        // manual POST is an ops safety valve only.
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/schedules/**").hasRole("OPERATIONS")
                        .requestMatchers(HttpMethod.PATCH,
                                "/api/v1/schedules/**").hasRole("OPERATIONS")
                        // Read of EMI schedule for a single loan - customer
                        // sees their own (read-only).
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/schedules/loan/**").hasAnyRole("OPERATIONS", "ADMIN", "CUSTOMER")
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/schedules/**").hasRole("OPERATIONS")

                        // ── Interest Accrual ──────────────────────────────
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/accruals/**").hasRole("OPERATIONS")
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/accruals/**").hasRole("OPERATIONS")
                        .requestMatchers(HttpMethod.DELETE,
                                "/api/v1/accruals/**").hasRole("OPERATIONS")

                        .anyRequest().authenticated()
                )
                .addFilterBefore(gatewayHeaderFilter,
                        UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}