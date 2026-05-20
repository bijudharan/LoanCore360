package com.loancore360.gl_ledger.security;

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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Component
public class GatewayHeaderFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(GatewayHeaderFilter.class);

    @Value("${jwt.secret}")
    private String secret;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain)
            throws ServletException, IOException {

        String userId   = request.getHeader("X-User-Id");
        String role     = request.getHeader("X-Role");
        String username = request.getHeader("X-Username");
        String authHdr  = request.getHeader("Authorization");

        log.info("[FILTER-DIAG] uri={} method={} hasAuth={} hasXRole={}",
                request.getRequestURI(), request.getMethod(),
                authHdr != null, role != null);

        if (userId != null && role != null) {
            // ── Gateway path ──────────────────────────────────────────────
            UsernamePasswordAuthenticationToken auth =
                    new UsernamePasswordAuthenticationToken(
                            username, null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + role))
                    );
            SecurityContextHolder.getContext().setAuthentication(auth);
            request.setAttribute("userId", Long.parseLong(userId));
            request.setAttribute("role", role);
            request.setAttribute("username", username);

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

                    log.info("[FILTER-DIAG] JWT parsed OK: role={} user={}",
                            parsedRole, parsedUsername);

                } catch (Exception e) {
                    log.error("[FILTER-DIAG] JWT parse FAILED: {} - {}",
                            e.getClass().getSimpleName(), e.getMessage());
                }
            }
        }

        chain.doFilter(request, response);
    }
}