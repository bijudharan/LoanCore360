package com.loanAccountandDisbursement.config;

import com.loanAccountandDisbursement.security.GatewayHeaderFilter;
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
                        .requestMatchers("/loanaccount/internal/**").authenticated()
                        // ── Loan Account ──────────────────────────────────
                        // OPERATIONS creates accounts
                        // ADMIN + OPERATIONS read for oversight and reconciliation
                        .requestMatchers(HttpMethod.POST,
                                "/loanaccount/**").hasRole("OPERATIONS")
                        // Customer can ONLY view their own loans via the
                        // customer-scoped endpoint. Ownership is enforced
                        // downstream in loan-app-mngmt-service (JWT propagates
                        // through Feign; getApplicationsByCustomer checks
                        // customer.userId == requesting userId). This matcher
                        // must come BEFORE the broader /loanaccount/** rule so
                        // the narrower grant wins.
                        .requestMatchers(HttpMethod.GET,
                                "/loanaccount/customer/**").hasAnyRole("OPERATIONS", "ADMIN", "CUSTOMER")
                        .requestMatchers(HttpMethod.GET,
                                "/loanaccount/**").hasAnyRole("OPERATIONS", "ADMIN")
                        // Status updates - OPERATIONS manages lifecycle
                        // (auto-close, NPA flip via internal Feign also uses OPERATIONS token)
                        .requestMatchers(HttpMethod.PATCH,
                                "/loanaccount/**").hasAnyRole("OPERATIONS", "ADMIN")

                        // ── Disbursement ──────────────────────────────────
                        // OPERATIONS initiates disbursements
                        // ADMIN + OPERATIONS read for oversight
                        .requestMatchers(HttpMethod.POST,
                                "/disbursement/**").hasRole("OPERATIONS")
                        .requestMatchers(HttpMethod.GET,
                                "/disbursement/**").hasAnyRole("OPERATIONS", "ADMIN")

                        // ── Everything else authenticated ──────────────────
                        .anyRequest().authenticated()
                )
                .addFilterBefore(gatewayHeaderFilter,
                        UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}