package com.Loan360.Notification.config;

import com.Loan360.Notification.security.GatewayHeaderFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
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
                        // Internal - called by other services
                        .requestMatchers(HttpMethod.POST,
                                "/notifications/internal").authenticated()
                        // User-facing
                        .requestMatchers(HttpMethod.GET,
                                "/notifications/user/**").hasAnyRole(
                                "CUSTOMER", "BRANCH_OFFICER", "ADMIN",
                                "APPROVER", "OPERATIONS")
                        .requestMatchers(HttpMethod.PUT,
                                "/notifications/*/read").hasAnyRole(
                                "CUSTOMER", "BRANCH_OFFICER", "ADMIN",
                                "APPROVER", "OPERATIONS")
                        .requestMatchers(HttpMethod.DELETE,
                                "/notifications/user/**").hasAnyRole(
                                "CUSTOMER", "BRANCH_OFFICER", "ADMIN",
                                "APPROVER", "OPERATIONS")
                        .requestMatchers(HttpMethod.DELETE,
                                "/notifications/**").hasAnyRole(
                                "CUSTOMER", "BRANCH_OFFICER", "ADMIN",
                                "APPROVER", "OPERATIONS")
                        .anyRequest().authenticated()
                )
                .addFilterBefore(gatewayHeaderFilter,
                        UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}