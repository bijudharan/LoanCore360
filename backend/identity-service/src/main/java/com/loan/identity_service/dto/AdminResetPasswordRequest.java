package com.loan.identity_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Used by ADMIN to reset any user's password (including their own).
 * No old-password check — admin has sudo-style override authority,
 * justified by the role gate at the controller layer.
 *
 * In real-world banking, this is paired with an audit-log row and an
 * out-of-band notification to the affected user so an unauthorised
 * reset is visible.
 */
public record AdminResetPasswordRequest(
        @NotBlank(message = "New password is required")
        @Size(min = 6, message = "New password must be at least 6 characters")
        String newPassword
) {}
