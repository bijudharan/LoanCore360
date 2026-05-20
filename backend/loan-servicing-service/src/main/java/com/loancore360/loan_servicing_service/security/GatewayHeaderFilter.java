package com.loancore360.loan_servicing_service.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Component
public class GatewayHeaderFilter extends OncePerRequestFilter {

    @Value("${jwt.secret}")
    private String secret;

    // ── ThreadLocal stores raw JWT for outgoing Feign calls ───────────────────
    private static final ThreadLocal<String> CURRENT_TOKEN = new ThreadLocal<>();

    public static String getCurrentToken() {
        return CURRENT_TOKEN.get();
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain)
            throws ServletException, IOException {

        String userId   = request.getHeader("X-User-Id");
        String role     = request.getHeader("X-Role");
        String username = request.getHeader("X-Username");

        if (userId != null && role != null) {
            // ── Gateway path - X-Role headers set by gateway ──────────────
            UsernamePasswordAuthenticationToken auth =
                    new UsernamePasswordAuthenticationToken(
                            username, null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + role))
                    );
            SecurityContextHolder.getContext().setAuthentication(auth);
            request.setAttribute("userId", Long.parseLong(userId));
            request.setAttribute("role", role);
            request.setAttribute("username", username);

            // Store raw JWT for outgoing Feign calls
            String authHeader = request.getHeader("Authorization");
            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                CURRENT_TOKEN.set(authHeader.substring(7));
            }

        } else {
            // ── Internal Feign path - parse JWT directly ──────────────────
            String authHeader = request.getHeader("Authorization");
            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                try {
                    String token = authHeader.substring(7);
                    SecretKey key = Keys.hmacShaKeyFor(
                            secret.getBytes(StandardCharsets.UTF_8));
                    Claims claims = Jwts.parser()
                            .verifyWith(key)
                            .build()
                            .parseSignedClaims(token)
                            .getPayload();

                    String parsedRole     = claims.get("role", String.class);
                    String parsedUsername = claims.getSubject();
                    Long   parsedUserId   = claims.get("userId", Long.class);

                    UsernamePasswordAuthenticationToken auth =
                            new UsernamePasswordAuthenticationToken(
                                    parsedUsername, null,
                                    List.of(new SimpleGrantedAuthority("ROLE_" + parsedRole))
                            );
                    SecurityContextHolder.getContext().setAuthentication(auth);
                    if (parsedUserId != null)
                        request.setAttribute("userId", parsedUserId);
                    request.setAttribute("role", parsedRole);
                    request.setAttribute("username", parsedUsername);

                    // Store raw JWT for outgoing Feign calls
                    CURRENT_TOKEN.set(token);

                } catch (Exception e) {
                    // Invalid token - let Spring Security handle it
                    logger.warn("JWT parse failed on internal Feign call: " + e.getMessage());
                }
            }
        }

        try {
            chain.doFilter(request, response);
        } finally {
            // Always clear ThreadLocal to prevent memory leaks
            CURRENT_TOKEN.remove();
        }
    }
}