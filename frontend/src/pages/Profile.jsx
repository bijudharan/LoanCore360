import React, { useState } from 'react';
import { KeyRound } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { authApi } from '../api/authApi';
import { ROLE_LABELS } from '../utils/constants';
import { toast } from 'react-toastify';

/**
 * My Profile — the canonical place every user goes to view their
 * identity AND change their password.
 *
 * Password-change behaviour per role:
 *  - Non-admin (Customer / Branch / Approver / Operations / Collections):
 *    must enter Current Password + New Password + Confirm Password.
 *    Backend calls /auth/change-password which verifies the old password
 *    via bcrypt before persisting the new one.
 *
 *  - Admin: sudo on self — only New Password + Confirm Password.
 *    Backend routes through /auth/admin/users/{adminId}/password, which
 *    skips the old-password check. This is the same Unix-sudo philosophy:
 *    the role itself authorises the operation. No self-notification is
 *    sent (no point pinging yourself).
 *
 * Admin resetting OTHER users' passwords is done from Admin → Users & Roles,
 * not here.
 */
const Profile = () => {
  const { user, customerId } = useAuth();
  const isAdmin = user?.role === 'ADMIN';

  const [pwForm, setPwForm] = useState({
    oldPassword: '',
    newPassword: '',
    confirmPassword: '',
  });
  const [submitting, setSubmitting] = useState(false);

  const handlePwChange = (e) => {
    setPwForm({ ...pwForm, [e.target.name]: e.target.value });
  };

  const handlePwSubmit = async (e) => {
    e.preventDefault();

    if (pwForm.newPassword !== pwForm.confirmPassword) {
      toast.error('New password and confirmation do not match');
      return;
    }
    if (pwForm.newPassword.length < 6) {
      toast.error('New password must be at least 6 characters');
      return;
    }
    if (!isAdmin && !pwForm.oldPassword) {
      toast.error('Please enter your current password');
      return;
    }

    setSubmitting(true);
    try {
      if (isAdmin) {
        // Admin sudo on self — backend skips old-password check.
        await authApi.adminResetPassword(user.userId, pwForm.newPassword);
        toast.success('Password updated (admin sudo)');
      } else {
        // Standard self-service path — old password verified by backend.
        await authApi.changePassword({
          oldPassword: pwForm.oldPassword,
          newPassword: pwForm.newPassword,
        });
        toast.success('Password updated successfully');
      }
      setPwForm({ oldPassword: '', newPassword: '', confirmPassword: '' });
    } catch {
      // axios interceptor surfaces the backend message
    } finally {
      setSubmitting(false);
    }
  };

  if (!user) return null;

  return (
    <div>
      <div className="page-header">
        <h1 className="page-title">My Profile</h1>
      </div>

      {/* ── Identity card ───────────────────────────────────────────── */}
      <div className="card" style={{ marginBottom: 24 }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 24, marginBottom: 24 }}>
          <div
            style={{
              width: 80,
              height: 80,
              borderRadius: '50%',
              background: 'linear-gradient(135deg, #1e3a8a, #3b82f6)',
              color: '#fff',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              fontSize: 36,
              fontWeight: 700,
            }}
          >
            {user.username?.charAt(0).toUpperCase()}
          </div>
          <div>
            <h2 style={{ marginBottom: 4 }}>{user.username}</h2>
            <p className="text-muted">{ROLE_LABELS[user.role] || user.role}</p>
          </div>
        </div>

        <div className="form-row">
          <div>
            <p className="text-muted" style={{ fontSize: 12 }}>User ID</p>
            <p><strong>#{user.userId ?? '-'}</strong></p>
          </div>
          <div>
            <p className="text-muted" style={{ fontSize: 12 }}>Username</p>
            <p><strong>{user.username}</strong></p>
          </div>
          <div>
            <p className="text-muted" style={{ fontSize: 12 }}>Role</p>
            <p><strong>{ROLE_LABELS[user.role] || user.role}</strong></p>
          </div>
          {customerId != null && (
            <div>
              <p className="text-muted" style={{ fontSize: 12 }}>Customer ID</p>
              <p><strong>#{customerId}</strong></p>
            </div>
          )}
        </div>
      </div>

      {/* ── Change Password ─────────────────────────────────────────── */}
      <div className="card" style={{ maxWidth: 560 }}>
        <h3 className="card-title" style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
          <KeyRound size={18} /> Change Password
        </h3>
        <p className="text-muted" style={{ fontSize: 13, marginTop: 0, marginBottom: 16 }}>
          {isAdmin
            ? 'Admin sudo: set a new password directly. No current password required.'
            : 'Confirm your current password, then set a new one.'}
        </p>

        <form onSubmit={handlePwSubmit}>
          {!isAdmin && (
            <div className="form-group">
              <label className="form-label">Current Password *</label>
              <input
                type="password"
                name="oldPassword"
                className="form-control"
                value={pwForm.oldPassword}
                onChange={handlePwChange}
                required
                autoComplete="current-password"
              />
            </div>
          )}

          <div className="form-group">
            <label className="form-label">New Password *</label>
            <input
              type="password"
              name="newPassword"
              className="form-control"
              value={pwForm.newPassword}
              onChange={handlePwChange}
              required
              minLength={6}
              autoComplete="new-password"
            />
          </div>

          <div className="form-group">
            <label className="form-label">Confirm New Password *</label>
            <input
              type="password"
              name="confirmPassword"
              className="form-control"
              value={pwForm.confirmPassword}
              onChange={handlePwChange}
              required
              minLength={6}
              autoComplete="new-password"
            />
          </div>

          <button
            type="submit"
            className="btn btn-primary"
            disabled={submitting}
          >
            {submitting ? 'Updating…' : 'Update Password'}
          </button>
        </form>
      </div>
    </div>
  );
};

export default Profile;
