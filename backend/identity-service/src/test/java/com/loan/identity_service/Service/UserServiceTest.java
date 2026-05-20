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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for UserService — focused on the business rules added in the
 * password-change + admin-user-management feature work:
 *  - register() must force role=CUSTOMER regardless of payload
 *  - changeOwnPassword() must verify old password and reject same-as-current
 *  - adminResetPassword() must skip notification when admin resets self
 *  - adminResetPassword() must fire ACCOUNT_SECURITY notification for other users
 *  - listAllUsers() must return all users mapped to UserResponse
 */
@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private NotificationClient notificationClient;

    @InjectMocks private UserService userService;

    private UserRegistrationRequest validRegistration;

    @BeforeEach
    void setUp() {
        validRegistration = new UserRegistrationRequest();
        validRegistration.setUsername("alice");
        validRegistration.setEmail("alice@bank.example");
        validRegistration.setPhone("+91-9000000001");
        validRegistration.setPassword("RawPassw0rd");
        // Even if the caller submits ADMIN, the service must force CUSTOMER.
        validRegistration.setRole(Role.ADMIN);
    }

    // ─────────────────────────────────────────────────────────────────
    // register()
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("register() forces role=CUSTOMER even if payload says ADMIN")
    void register_forcesCustomerRole() {
        when(userRepository.existsByEmail("alice@bank.example")).thenReturn(false);
        when(userRepository.existsByUsername("alice")).thenReturn(false);
        when(passwordEncoder.encode("RawPassw0rd")).thenReturn("hash$$$");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User saved = inv.getArgument(0);
            saved.setUserId(42L);
            return saved;
        });

        UserResponse response = userService.register(validRegistration);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());

        assertEquals(Role.CUSTOMER, captor.getValue().getRole(),
                "Self-registration must always create a CUSTOMER regardless of payload");
        assertEquals("hash$$$", captor.getValue().getPassword(),
                "Password must be stored as the bcrypt hash, not plaintext");
        assertEquals(Role.CUSTOMER, response.getRole());
        assertEquals(42L, response.getUserId());
    }

    @Test
    @DisplayName("register() rejects duplicate email with DuplicateResourceException")
    void register_duplicateEmail_throws() {
        when(userRepository.existsByEmail("alice@bank.example")).thenReturn(true);

        assertThrows(DuplicateResourceException.class,
                () -> userService.register(validRegistration));
        verify(userRepository, never()).save(any());
    }

    // ─────────────────────────────────────────────────────────────────
    // adminCreateUser()
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("adminCreateUser() honours the role the admin requested")
    void adminCreateUser_respectsRequestedRole() {
        validRegistration.setRole(Role.BRANCH_OFFICER);
        when(userRepository.existsByEmail(any())).thenReturn(false);
        when(userRepository.existsByUsername(any())).thenReturn(false);
        when(passwordEncoder.encode(any())).thenReturn("hash$$$");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse response = userService.adminCreateUser(validRegistration);

        assertEquals(Role.BRANCH_OFFICER, response.getRole(),
                "Admin-created users must keep the role the admin specified");
    }

    // ─────────────────────────────────────────────────────────────────
    // changeOwnPassword()
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("changeOwnPassword() rejects wrong current password")
    void changeOwnPassword_wrongOldPassword_throws() {
        User existing = new User();
        existing.setUserId(7L);
        existing.setPassword("currentHash");
        when(userRepository.findById(7L)).thenReturn(Optional.of(existing));
        when(passwordEncoder.matches("wrongOld", "currentHash")).thenReturn(false);

        assertThrows(InvalidCredentialsException.class,
                () -> userService.changeOwnPassword(7L, "wrongOld", "newPass1"));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("changeOwnPassword() rejects same-as-current password")
    void changeOwnPassword_sameAsOld_throws() {
        User existing = new User();
        existing.setUserId(7L);
        existing.setPassword("currentHash");
        when(userRepository.findById(7L)).thenReturn(Optional.of(existing));
        when(passwordEncoder.matches("oldPass", "currentHash")).thenReturn(true);
        when(passwordEncoder.matches("oldPass", "currentHash")).thenReturn(true);

        assertThrows(InvalidCredentialsException.class,
                () -> userService.changeOwnPassword(7L, "oldPass", "oldPass"));
    }

    @Test
    @DisplayName("changeOwnPassword() persists bcrypt hash on success")
    void changeOwnPassword_success_persistsHash() {
        User existing = new User();
        existing.setUserId(7L);
        existing.setPassword("currentHash");
        when(userRepository.findById(7L)).thenReturn(Optional.of(existing));
        when(passwordEncoder.matches("oldPass", "currentHash")).thenReturn(true);
        when(passwordEncoder.matches("newPass2", "currentHash")).thenReturn(false);
        when(passwordEncoder.encode("newPass2")).thenReturn("newHash");

        userService.changeOwnPassword(7L, "oldPass", "newPass2");

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertEquals("newHash", captor.getValue().getPassword());
    }

    // ─────────────────────────────────────────────────────────────────
    // adminResetPassword()
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("adminResetPassword() on another user fires ACCOUNT_SECURITY notification")
    void adminResetPassword_other_notifies() {
        User target = new User();
        target.setUserId(2L);
        target.setPassword("oldHash");
        when(userRepository.findById(2L)).thenReturn(Optional.of(target));
        when(passwordEncoder.encode("newAdminPass")).thenReturn("newHash");

        userService.adminResetPassword(1L, 2L, "newAdminPass");

        ArgumentCaptor<NotificationRequest> notifCaptor =
                ArgumentCaptor.forClass(NotificationRequest.class);
        verify(notificationClient).sendNotification(notifCaptor.capture());

        NotificationRequest fired = notifCaptor.getValue();
        assertEquals(2L, fired.userId(),
                "Notification must target the user whose password was reset");
        assertEquals("ACCOUNT_SECURITY", fired.category());
        assertNull(fired.applicationId(),
                "applicationId is null because the event is not loan-related");
        assertTrue(fired.message().toLowerCase().contains("password"),
                "Message must mention the password reset");
    }

    @Test
    @DisplayName("adminResetPassword() on self does NOT fire a notification")
    void adminResetPassword_self_doesNotNotify() {
        User self = new User();
        self.setUserId(1L);
        self.setPassword("oldHash");
        when(userRepository.findById(1L)).thenReturn(Optional.of(self));
        when(passwordEncoder.encode("newAdminPass")).thenReturn("newHash");

        userService.adminResetPassword(1L, 1L, "newAdminPass");

        verify(notificationClient, never()).sendNotification(any());
    }

    @Test
    @DisplayName("adminResetPassword() throws ResourceNotFoundException when target user is missing")
    void adminResetPassword_targetMissing_throws() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> userService.adminResetPassword(1L, 99L, "anything"));
        verify(notificationClient, never()).sendNotification(any());
    }

    @Test
    @DisplayName("adminResetPassword() still completes successfully even if the notification call fails")
    void adminResetPassword_notificationFailure_doesNotBreakReset() {
        User target = new User();
        target.setUserId(2L);
        target.setPassword("oldHash");
        when(userRepository.findById(2L)).thenReturn(Optional.of(target));
        when(passwordEncoder.encode("newPass")).thenReturn("newHash");
        doThrow(new RuntimeException("notif-down"))
                .when(notificationClient).sendNotification(any());

        // Must NOT throw — security operation must succeed even if the
        // out-of-band notification fails.
        assertDoesNotThrow(() -> userService.adminResetPassword(1L, 2L, "newPass"));

        verify(userRepository).save(any(User.class));
    }

    // ─────────────────────────────────────────────────────────────────
    // listAllUsers()
    // ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("listAllUsers() maps every User entity to a UserResponse")
    void listAllUsers_mapsAllEntities() {
        User u1 = buildUser(1L, "admin1", Role.ADMIN);
        User u2 = buildUser(2L, "branch1", Role.BRANCH_OFFICER);
        when(userRepository.findAll()).thenReturn(List.of(u1, u2));

        List<UserResponse> result = userService.listAllUsers();

        assertEquals(2, result.size());
        assertEquals("admin1", result.get(0).getUsername());
        assertEquals(Role.BRANCH_OFFICER, result.get(1).getRole());
    }

    private User buildUser(Long id, String username, Role role) {
        User u = new User();
        u.setUserId(id);
        u.setUsername(username);
        u.setEmail(username + "@bank.example");
        u.setPhone("+91-90000000" + id);
        u.setRole(role);
        u.setPassword("hash");
        return u;
    }
}
