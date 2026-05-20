package Delinquency_Collections_NPAModule.config;

import Delinquency_Collections_NPAModule.security.GatewayHeaderFilter;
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
                        .requestMatchers(
                                "/api/collections/internal/**").authenticated()

                        // ── Resolve - COLLECTIONS + ADMIN ─────────────────
                        .requestMatchers(HttpMethod.PATCH,
                                "/api/collections/resolve/**")
                        .hasAnyRole("COLLECTIONS", "ADMIN")

                        // ── End-of-day sweep + single-loan DPD refresh ────
                        // Operations triggers these from its sweep button
                        // (right after marking installments overdue), so we
                        // grant OPERATIONS in addition to COLLECTIONS + ADMIN.
                        // Notify-customer stays COLLECTIONS-only via the
                        // generic matcher below; ops doesn't write outreach.
                        .requestMatchers(HttpMethod.POST,
                                "/api/collections/sync-all")
                        .hasAnyRole("COLLECTIONS", "ADMIN", "OPERATIONS")
                        .requestMatchers(HttpMethod.POST,
                                "/api/collections/sync-status/**")
                        .hasAnyRole("COLLECTIONS", "ADMIN", "OPERATIONS")

                        // ── Collections - COLLECTIONS owns this module ─────
                        .requestMatchers(
                                "/api/collections/**").hasAnyRole("COLLECTIONS", "ADMIN")

                        .anyRequest().authenticated()
                )
                .addFilterBefore(gatewayHeaderFilter,
                        UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}