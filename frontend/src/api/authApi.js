import axiosClient from './axiosClient';
import { SERVICE } from '../utils/constants';

// Backend: identity-service. Gateway routes /identity-service/** to the
// identity-service Eureka instance.
//
// Endpoints backed by real implementation:
//   POST /auth/register                       – public self-registration (role forced to CUSTOMER backend-side)
//   POST /auth/login                          – returns JWT
//   POST /auth/logout                         – writes audit row
//   POST /auth/change-password                – authenticated self-service password change
//   POST /auth/admin/users                    – ADMIN provisions a staff user with any role
//   GET  /auth/admin/users                    – ADMIN lists all users
//   POST /auth/admin/users/{userId}/password  – ADMIN sudo password reset (notifies the affected user)
//
// Self-registration intentionally cannot create staff roles. Staff are
// provisioned only by an existing admin — the bank's first admin is
// seeded at deploy time (see identity_db.users seed insert).
export const authApi = {
  // ─── Public ────────────────────────────────────────────────────────────
  login: (credentials) => axiosClient.post(`${SERVICE.IDENTITY}/auth/login`, credentials),

  // Self-registration. Backend forces role=CUSTOMER regardless of payload.
  register: (data) => axiosClient.post(`${SERVICE.IDENTITY}/auth/register`, data),

  // Silent so a failed network call doesn't pop a toast right as we're
  // navigating to /login.
  logout: () =>
    axiosClient.post(`${SERVICE.IDENTITY}/auth/logout`, null, { silent: true }),

  // ─── Authenticated self-service ────────────────────────────────────────
  // Caller must supply current password. Backend reads userId from the JWT.
  changePassword: ({ oldPassword, newPassword }) =>
    axiosClient.post(`${SERVICE.IDENTITY}/auth/change-password`, {
      oldPassword,
      newPassword,
    }),

  // ─── Admin sudo ────────────────────────────────────────────────────────
  // Backend enforces ROLE_ADMIN via @PreAuthorize.
  adminListUsers: () =>
    axiosClient.get(`${SERVICE.IDENTITY}/auth/admin/users`),

  adminCreateUser: (data) =>
    axiosClient.post(`${SERVICE.IDENTITY}/auth/admin/users`, data),

  // Admin sudo password reset. No old-password check.
  // Fires a notification to the affected user (unless adminId === userId).
  adminResetPassword: (userId, newPassword) =>
    axiosClient.post(
      `${SERVICE.IDENTITY}/auth/admin/users/${userId}/password`,
      { newPassword }
    ),

  // No /auth/me endpoint server-side; AuthContext decodes the JWT instead.
  getProfile: () => Promise.resolve({ data: null }),
};
