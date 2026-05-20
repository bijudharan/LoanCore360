package com.loan.identity_service.Service;

import com.loan.identity_service.client.NotificationClient;
import com.loan.identity_service.dto.NotificationRequest;
import com.loan.identity_service.dto.UserRegistrationRequest;
import com.loan.identity_service.dto.UserResponse;
import com.loan.identity_service.entity.User;
import com.loan.identity_service.enums.Role;
import com.loan.identity_service.exception.DuplicateResourceException;
import com.loan.identity_service.exception.InvalidCredentialsException;
import com.loan.identity_service.exception.ResourceNotFoundException;
import com.loan.identity_service.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final NotificationClient notificationClient;

    public UserService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       NotificationClient notificationClient) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.notificationClient = notificationClient;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Public self-registration — always creates CUSTOMER, ignoring any role
    // value the caller submitted. Staff users (BRANCH_OFFICER / APPROVER /
    // OPERATIONS / COLLECTIONS / ADMIN) must be provisioned by an existing
    // admin via adminCreateUser(). This matches how real banks bootstrap a
    // staff identity — the bank's first admin is seeded at deploy time, and
    // every downstream staff account is created by an authenticated admin
    // through an audit-logged channel. Customers can self-register because
    // they're external to the bank; staff cannot.
    // ─────────────────────────────────────────────────────────────────────────
    public UserResponse register(UserRegistrationRequest request) {
        return persistNewUser(request, Role.CUSTOMER);
    }

    /**
     * Admin-only user provisioning. Honours the role the admin specified.
     * SecurityConfig restricts the calling endpoint to ROLE_ADMIN, so by
     * the time we get here we trust the caller.
     */
    public UserResponse adminCreateUser(UserRegistrationRequest request) {
        Role desired = request.getRole() != null ? request.getRole() : Role.CUSTOMER;
        return persistNewUser(request, desired);
    }

    private UserResponse persistNewUser(UserRegistrationRequest request, Role role) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new DuplicateResourceException(
                    "An account with email '" + request.getEmail() + "' already exists. Try logging in instead.");
        }
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new DuplicateResourceException(
                    "Username '" + request.getUsername() + "' is already taken. Please choose another.");
        }

        User user = new User();
        user.setUsername(request.getUsername());
        user.setEmail(request.getEmail());
        user.setPhone(request.getPhone());
        user.setRole(role);
        user.setPassword(passwordEncoder.encode(request.getPassword()));

        User saved = userRepository.save(user);
        return toResponse(saved);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Password management
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Self-service password change. Requires the current password.
     * Used by every non-admin role, AND by admins when they want to follow
     * the regular flow. Admins can also call adminResetPassword() on
     * themselves to skip the old-password check (sudo override).
     */
    public void changeOwnPassword(Long userId, String oldPassword, String newPassword) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User not found with id: " + userId));

        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new InvalidCredentialsException(
                    "Current password is incorrect");
        }
        if (passwordEncoder.matches(newPassword, user.getPassword())) {
            throw new InvalidCredentialsException(
                    "New password must be different from current password");
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        log.info("Password self-changed for userId={}", userId);
    }

    /**
     * Admin reset — sudo-style override. No old-password check.
     * - When targetUserId == adminUserId, admin is resetting their own
     *   password (e.g. forgot it locally, has out-of-band auth).
     * - Otherwise admin is resetting another user's password. Always fires
     *   a notification to that user so they see the change and can react
     *   if it wasn't expected.
     */
    public void adminResetPassword(Long adminUserId, Long targetUserId, String newPassword) {
        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User not found with id: " + targetUserId));

        target.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(target);
        log.info("Password admin-reset for userId={} by adminId={}", targetUserId, adminUserId);

        // Notify the affected user — but only if it's NOT the admin
        // resetting their own password (no need to ping yourself).
        if (!targetUserId.equals(adminUserId)) {
            try {
                notificationClient.sendNotification(new NotificationRequest(
                        targetUserId,
                        null,   // applicationId — not relevant for security events
                        "Your account password was reset by an administrator. " +
                                "If you did not request this, contact the bank immediately.",
                        "ACCOUNT_SECURITY",
                        "PASSWORD_RESET_BY_ADMIN"
                ));
            } catch (Exception e) {
                // Notification failure must not break the password reset itself.
                // Log loudly so an operator can replay.
                log.warn("Notification failed after admin password reset for userId={}: {}",
                        targetUserId, e.getMessage());
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Admin listing
    // ─────────────────────────────────────────────────────────────────────────
    public List<UserResponse> listAllUsers() {
        return userRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    // ─────────────────────────────────────────────────────────────────────────
    private UserResponse toResponse(User u) {
        return UserResponse.builder()
                .userId(u.getUserId())
                .username(u.getUsername())
                .email(u.getEmail())
                .phone(u.getPhone())
                .role(u.getRole())
                .build();
    }
}
