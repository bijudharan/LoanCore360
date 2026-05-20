package com.loancore360.product_service.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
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
@Slf4j
public class GatewayHeaderFilter extends OncePerRequestFilter {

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

        // ── Path 1: Request came through gateway ──────────────────────────────
        // Gateway validated JWT and set X-Role/X-User-Id headers
        if (userId != null && role != null) {
            UsernamePasswordAuthenticationToken auth =
                    new UsernamePasswordAuthenticationToken(
                            username, null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + role))
                    );
            SecurityContextHolder.getContext().setAuthentication(auth);
            request.setAttribute("userId", Long.parseLong(userId));
            request.setAttribute("role", role);
            request.setAttribute("username", username);

            // ── Path 2: Internal Feign call - no gateway headers ─────────────────
            // FeignClientConfig forwards the original Bearer token
            // Parse it directly, same as identity-service does
        } else {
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

                    if (parsedUserId != null) {
                        request.setAttribute("userId", parsedUserId);
                    }
                    request.setAttribute("role", parsedRole);
                    request.setAttribute("username", parsedUsername);

                    log.debug("Internal Feign call authenticated - user={} role={}",
                            parsedUsername, parsedRole);

                } catch (Exception e) {
                    log.warn("Invalid Bearer token on internal call - {}",
                            e.getMessage());
                }
            }
        }

        chain.doFilter(request, response);
    }
}