package com.loan.identity_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Used by self-service password change. Non-admin users must prove
 * they hold the current password before setting a new one.
 *
 * For ADMIN users, see AdminResetPasswordRequest (no old-password check).
 */
public record ChangePasswordRequest(
        @NotBlank(message = "Current password is required")
        String oldPassword,

        @NotBlank(message = "New password is required")
        @Size(min = 6, message = "New password must be at least 6 characters")
        String newPassword
) {}
