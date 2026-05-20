package com.loancore360.m22.config;

import com.loancore360.m22.security.GatewayHeaderFilter;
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

                        // ── Swagger / OpenAPI ─────────────────────────────
                        .requestMatchers(
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/api-docs/**",
                                "/v3/api-docs/**"
                        ).permitAll()

                        // ── Actuator ──────────────────────────────────────
                        .requestMatchers("/actuator/**").permitAll()
                        .requestMatchers("/api/v1/applications/internal/**").authenticated()
                        // Internal customer endpoints (service-to-service):
                        //   GET  /api/v1/customers/internal/{id}/status
                        //   POST /api/v1/customers/internal/{id}/status?status=...
                        // Used by loan-account-and-disburse-service to gate
                        // loan-account creation on customer BLACKLISTED, and
                        // by delinquency-collection-npa-service to flip a
                        // customer to BLACKLISTED during NPA propagation.
                        // No role check - just an authenticated Feign caller -
                        // same pattern as /applications/internal/**.
                        .requestMatchers("/api/v1/customers/internal/**").authenticated()
                        // ── Customers ─────────────────────────────────────
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/customers/**").hasAnyRole("BRANCH_OFFICER", "ADMIN", "CUSTOMER")
                        .requestMatchers(HttpMethod.PUT,
                                "/api/v1/customers/**").hasAnyRole("BRANCH_OFFICER", "ADMIN")
                        // submit - BRANCH_OFFICER only
                        .requestMatchers(HttpMethod.PATCH,
                                "/api/v1/applications/*/submit").hasAnyRole("BRANCH_OFFICER", "ADMIN")
                        // remarks - BRANCH_OFFICER only
                        .requestMatchers(HttpMethod.PATCH,
                                "/api/v1/applications/*/remarks").hasAnyRole("BRANCH_OFFICER", "ADMIN")
                        // internal status - appraisal-service only (JWT fallback)
                        .requestMatchers(HttpMethod.PATCH,
                                "/api/v1/applications/internal/*/status").authenticated()
// direct status update - locked down, nobody calls this directly
                        .requestMatchers(HttpMethod.PATCH,
                                "/api/v1/applications/*/status").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE,
                                "/api/v1/customers/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/customers/**").hasAnyRole(
                                "BRANCH_OFFICER", "ADMIN", "CUSTOMER", "APPROVER")

                        // ── Loan Applications ─────────────────────────────
                        // Two-stage application:
                        //   Stage 1 (Intent): CUSTOMER creates the application in DRAFT.
                        //   Stage 2 (Capture): BRANCH_OFFICER reviews, collects KYC docs,
                        //                      then PATCH /submit moves it to SUBMITTED.
                        // PATCH /submit is intentionally restricted to BRANCH_OFFICER only
                        // (already configured above), so the customer cannot escalate their
                        // own draft past Stage 1.
                        //
                        // request-info - branch officer asks customer for more info.
                        // Must come BEFORE the broader POST rule, otherwise CUSTOMER
                        // would be able to call it on their own applications.
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/applications/*/request-info").hasAnyRole("BRANCH_OFFICER", "ADMIN")
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/applications/**").hasAnyRole("BRANCH_OFFICER", "ADMIN", "CUSTOMER")
                        .requestMatchers(HttpMethod.PUT,
                                "/api/v1/applications/**").hasAnyRole("BRANCH_OFFICER", "ADMIN")
                        .requestMatchers(HttpMethod.PATCH,
                                "/api/v1/applications/**").hasAnyRole("BRANCH_OFFICER", "ADMIN")
                        // DELETE - customer can delete their OWN DRAFT applications
                        // (the service layer enforces status == DRAFT).
                        .requestMatchers(HttpMethod.DELETE,
                                "/api/v1/applications/**").hasAnyRole("ADMIN", "CUSTOMER")
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/applications/**").hasAnyRole(
                                "BRANCH_OFFICER", "ADMIN", "CUSTOMER", "APPROVER", "OPERATIONS")

                        // ── Loan Documents ────────────────────────────────
                        // Customers upload their own KYC/income documents.
                        // Branch officers and admins can also upload on their behalf.
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/applications/*/documents/**").hasAnyRole("BRANCH_OFFICER", "ADMIN", "CUSTOMER")
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/applications/*/documents/**").hasAnyRole(
                                "BRANCH_OFFICER", "ADMIN", "APPROVER", "CUSTOMER")
                        // Verification is still a privileged action - keep it branch-officer/admin only.
                        .requestMatchers(HttpMethod.PATCH,
                                "/api/v1/applications/*/documents/**").hasAnyRole("BRANCH_OFFICER", "ADMIN")
                        // Customer can delete their own uploaded docs but ONLY
                        // while the application is still DRAFT - service layer
                        // enforces that check.
                        .requestMatchers(HttpMethod.DELETE,
                                "/api/v1/applications/*/documents/**").hasAnyRole("ADMIN", "CUSTOMER")

                        // ── Global Documents ──────────────────────────────
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/documents/**").hasRole("ADMIN")

                        // ── Everything else must be authenticated ─────────
                        .anyRequest().authenticated()
                )
                // ✅ GatewayHeaderFilter replaces JwtAuthenticationFilter
                // No JWT parsing - reads X-User-Id, X-Role, X-Username from gateway
                .addFilterBefore(gatewayHeaderFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}