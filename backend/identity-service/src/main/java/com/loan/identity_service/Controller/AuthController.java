package com.loan.identity_service.Controller;

import com.loan.identity_service.Service.AuditLogService;
import com.loan.identity_service.Service.UserService;
import com.loan.identity_service.dto.AdminResetPasswordRequest;
import com.loan.identity_service.dto.AuthResponse;
import com.loan.identity_service.dto.ChangePasswordRequest;
import com.loan.identity_service.dto.LoginRequest;
import com.loan.identity_service.dto.UserRegistrationRequest;
import com.loan.identity_service.dto.UserResponse;
import com.loan.identity_service.entity.User;
import com.loan.identity_service.exception.InvalidCredentialsException;
import com.loan.identity_service.exception.ResourceNotFoundException;
import com.loan.identity_service.repository.UserRepository;
import com.loan.identity_service.security.JwtService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final UserService userService;
    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogService auditLogService;

    public AuthController(UserService userService,
                          JwtService jwtService,
                          UserRepository userRepository,
                          PasswordEncoder passwordEncoder,
                          AuditLogService auditLogService) {

        this.userService = userService;
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditLogService = auditLogService;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Public endpoints — permitAll in SecurityConfig
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Public self-registration. UserService forces role=CUSTOMER regardless
     * of what's submitted. Staff users (BRANCH_OFFICER / APPROVER / OPERATIONS
     * / COLLECTIONS / ADMIN) cannot self-register — they must be provisioned
     * by an existing ADMIN via /auth/admin/users.
     */
    @PostMapping("/register")
    public UserResponse register(@Valid @RequestBody UserRegistrationRequest request) {
        return userService.register(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest loginRequest, HttpServletRequest request) {
        User user = userRepository.findByUsername(loginRequest.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with username: " + loginRequest.getUsername()));

        if (passwordEncoder.matches(loginRequest.getPassword(), user.getPassword())) {
            String token = jwtService.generateToken(
                    user.getUsername(),
                    user.getUserId(),
                    user.getRole().name()
            );
            auditLogService.logLogin(user.getUserId(), user.getRole().name(), request);

            return new AuthResponse(token, user.getUsername(), user.getRole().name());
        }

        throw new InvalidCredentialsException("Password is incorrect");
    }

    // /auth/** is permitAll in SecurityConfig, so we manually extract the
    // userId/role from the bearer token to record who logged out. If no token
    // (or an invalid/expired one) is present, we still return 200 so the
    // client can clear its local session - we just don't write an audit row.
    @PostMapping("/logout")
    public ResponseEntity<Map<String, Object>> logout(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);
            try {
                Long userId = jwtService.extractUserId(token);
                String role = jwtService.extractRole(token);
                auditLogService.logLogout(userId, role, request);
            } catch (Exception ignored) {
                // expired / malformed token - proceed without audit entry
            }
        }
        return ResponseEntity.ok(Map.of("message", "Logged out successfully"));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Authenticated endpoints — any logged-in user can change their own password
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Self-service password change. Caller must supply the current password.
     * The userId is taken from the validated JWT (via JwtAuthenticationFilter)
     * so a caller cannot change another user's password through this route.
     */
    @PostMapping("/change-password")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> changePassword(
            @Valid @RequestBody ChangePasswordRequest body,
            HttpServletRequest request) {

        Long userId = currentUserId(request);
        userService.changeOwnPassword(userId, body.oldPassword(), body.newPassword());
        return ResponseEntity.ok(Map.of(
                "message", "Password updated successfully"
        ));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // ADMIN endpoints — SecurityConfig restricts /auth/admin/** to ROLE_ADMIN
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Admin provisions a new user with any role. This is how staff accounts
     * are created — bank admin creates branch officers, approvers, etc.
     */
    @PostMapping("/admin/users")
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse adminCreateUser(@Valid @RequestBody UserRegistrationRequest request) {
        return userService.adminCreateUser(request);
    }

    /**
     * Admin lists all users. Useful for the Users & Roles admin page.
     */
    @GetMapping("/admin/users")
    @PreAuthorize("hasRole('ADMIN')")
    public List<UserResponse> adminListUsers() {
        return userService.listAllUsers();
    }

    /**
     * Admin sudo password reset. No old-password check.
     * Fires a notification to the affected user (unless it's the admin
     * resetting their own password).
     */
    @PostMapping("/admin/users/{userId}/password")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> adminResetPassword(
            @PathVariable Long userId,
            @Valid @RequestBody AdminResetPasswordRequest body,
            HttpServletRequest request) {

        Long adminId = currentUserId(request);
        userService.adminResetPassword(adminId, userId, body.newPassword());
        return ResponseEntity.ok(Map.of(
                "message", "Password reset successfully"
        ));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Helpers
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Reads userId from the request attribute set by JwtAuthenticationFilter.
     * The filter only sets this attribute when it successfully validated the
     * bearer token, so by the time we reach a @PreAuthorize-guarded method
     * the attribute is reliable.
     */
    private Long currentUserId(HttpServletRequest request) {
        Object raw = request.getAttribute("userId");
        if (raw instanceof Long l) return l;
        if (raw instanceof Number n) return n.longValue();
        if (raw instanceof String s) {
            try { return Long.parseLong(s); } catch (NumberFormatException ignored) {}
        }
        throw new InvalidCredentialsException("Could not determine current user from token");
    }
}
