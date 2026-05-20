import React, { useState, useEffect, useCallback, useMemo } from 'react';
import { KeyRound, UserPlus, Search, X, ChevronLeft, ChevronRight } from 'lucide-react';
import { authApi } from '../../api/authApi';
import { ROLES, ROLE_LABELS } from '../../utils/constants';
import { useAuth } from '../../context/AuthContext';
import Modal from '../../components/common/Modal';
import Badge from '../../components/common/Badge';
import { toast } from 'react-toastify';

/**
 * Admin → Users & Roles
 *
 * Provides:
 *  - Create new user with any role (Branch Officer, Approver, etc.)
 *  - List of all users in the system
 *  - Per-user "Reset Password" sudo button — opens a modal,
 *    admin enters a new password directly. Notification is fired to the
 *    affected user automatically by the backend, unless the admin is
 *    resetting their own row (no point notifying yourself).
 *  - Client-side search + role filter + pagination so the page stays
 *    responsive once the user table grows.
 *
 * Note: Public /auth/register only creates CUSTOMER. Staff creation MUST
 * go through this page (which calls /auth/admin/users behind the scenes).
 *
 * SCALING TODO (Phase 2):
 *   The current /auth/admin/users endpoint returns the full list. At
 *   bank scale (millions of users) that's a non-starter — both the
 *   network response and the in-memory filtering done here would
 *   degrade. The proper fix is server-side: replace the endpoint with
 *   GET /auth/admin/users?search=<q>&role=<r>&page=<n>&size=<s>,
 *   return Page<UserResponse>, and have this component pass q/r/page
 *   to the backend. The UI plumbing here (debounced search, role
 *   filter, page navigation) is shaped so the swap is a one-file
 *   change once that endpoint exists.
 */

const PAGE_SIZE = 20;

const Users = () => {
  const { user: currentUser } = useAuth();

  // ─── Create-user form state ────────────────────────────────────────
  const [formData, setFormData] = useState({
    username: '',
    email: '',
    phone: '',
    password: '',
    role: 'CUSTOMER',
  });
  const [submitting, setSubmitting] = useState(false);

  // ─── User list state ───────────────────────────────────────────────
  const [users, setUsers] = useState([]);
  const [loadingUsers, setLoadingUsers] = useState(false);

  // ─── Search / filter / pagination state ────────────────────────────
  const [search, setSearch] = useState('');           // raw input
  const [debouncedSearch, setDebouncedSearch] = useState(''); // debounced copy
  const [roleFilter, setRoleFilter] = useState('ALL');
  const [page, setPage] = useState(1);

  // ─── Reset-password modal state ────────────────────────────────────
  const [resetTarget, setResetTarget] = useState(null);
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [resetting, setResetting] = useState(false);

  const loadUsers = useCallback(async () => {
    setLoadingUsers(true);
    try {
      const list = await authApi.adminListUsers();
      setUsers(Array.isArray(list) ? list : []);
    } catch {
      // interceptor handles
    } finally {
      setLoadingUsers(false);
    }
  }, []);

  useEffect(() => {
    loadUsers();
  }, [loadUsers]);

  // Debounce search input by 200ms so we don't recompute the filtered
  // list on every keystroke. This matters when the in-memory list grows
  // toward the upper bound the client-side approach can handle (~5k rows).
  useEffect(() => {
    const t = setTimeout(() => setDebouncedSearch(search.trim().toLowerCase()), 200);
    return () => clearTimeout(t);
  }, [search]);

  // Reset to page 1 whenever the active filter changes; otherwise users
  // could land on an empty page after narrowing the result set.
  useEffect(() => {
    setPage(1);
  }, [debouncedSearch, roleFilter]);

  // ─── Derived state — filtered + paginated view ─────────────────────
  const filtered = useMemo(() => {
    return users.filter((u) => {
      if (roleFilter !== 'ALL' && u.role !== roleFilter) return false;
      if (!debouncedSearch) return true;
      const q = debouncedSearch;
      return (
        (u.username || '').toLowerCase().includes(q) ||
        (u.email || '').toLowerCase().includes(q) ||
        (u.phone || '').toLowerCase().includes(q) ||
        String(u.userId || '').includes(q)
      );
    });
  }, [users, debouncedSearch, roleFilter]);

  const totalPages = Math.max(1, Math.ceil(filtered.length / PAGE_SIZE));
  const safePage = Math.min(page, totalPages);
  const pageRows = useMemo(
    () => filtered.slice((safePage - 1) * PAGE_SIZE, safePage * PAGE_SIZE),
    [filtered, safePage]
  );

  // ─── Handlers ──────────────────────────────────────────────────────

  const handleCreate = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      const created = await authApi.adminCreateUser(formData);
      toast.success(
        `User created: ${created?.username || formData.username} (${ROLE_LABELS[formData.role]})`
      );
      setFormData({ username: '', email: '', phone: '', password: '', role: 'CUSTOMER' });
      loadUsers();
    } catch {
      // interceptor handles
    } finally {
      setSubmitting(false);
    }
  };

  const openResetModal = (u) => {
    setResetTarget(u);
    setNewPassword('');
    setConfirmPassword('');
  };

  const closeResetModal = () => {
    setResetTarget(null);
    setNewPassword('');
    setConfirmPassword('');
  };

  const handleResetSubmit = async (e) => {
    e.preventDefault();
    if (newPassword !== confirmPassword) {
      toast.error('Passwords do not match');
      return;
    }
    if (newPassword.length < 6) {
      toast.error('Password must be at least 6 characters');
      return;
    }
    setResetting(true);
    try {
      await authApi.adminResetPassword(resetTarget.userId, newPassword);
      const isSelf = resetTarget.userId === currentUser?.userId;
      toast.success(
        isSelf
          ? 'Your password was reset (admin sudo)'
          : `Password reset for ${resetTarget.username}. They will be notified.`
      );
      closeResetModal();
    } catch {
      // interceptor handles
    } finally {
      setResetting(false);
    }
  };

  const clearSearch = () => setSearch('');
  const hasActiveFilter = debouncedSearch !== '' || roleFilter !== 'ALL';
  const clearAllFilters = () => {
    setSearch('');
    setRoleFilter('ALL');
  };

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Users & Roles</h1>
          <p className="page-subtitle">
            Provision staff users and reset passwords. Self-registration only creates Customers — staff must be created here.
          </p>
        </div>
      </div>

      {/* ── Create new user ─────────────────────────────────────────── */}
      <div className="card" style={{ maxWidth: 760, marginBottom: 24 }}>
        <h3 className="card-title" style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
          <UserPlus size={18} /> Create New User
        </h3>
        <form onSubmit={handleCreate}>
          <div className="form-row">
            <div className="form-group">
              <label className="form-label">Username *</label>
              <input
                type="text"
                className="form-control"
                value={formData.username}
                onChange={(e) => setFormData({ ...formData, username: e.target.value })}
                required
              />
            </div>
            <div className="form-group">
              <label className="form-label">Email *</label>
              <input
                type="email"
                className="form-control"
                value={formData.email}
                onChange={(e) => setFormData({ ...formData, email: e.target.value })}
                required
              />
            </div>
          </div>
          <div className="form-row">
            <div className="form-group">
              <label className="form-label">Phone *</label>
              <input
                type="tel"
                className="form-control"
                value={formData.phone}
                onChange={(e) => setFormData({ ...formData, phone: e.target.value })}
                required
              />
            </div>
            <div className="form-group">
              <label className="form-label">Role *</label>
              <select
                className="form-control"
                value={formData.role}
                onChange={(e) => setFormData({ ...formData, role: e.target.value })}
              >
                {Object.values(ROLES).map((r) => (
                  <option key={r} value={r}>{ROLE_LABELS[r]}</option>
                ))}
              </select>
            </div>
          </div>
          <div className="form-group">
            <label className="form-label">Initial Password *</label>
            <input
              type="password"
              className="form-control"
              value={formData.password}
              onChange={(e) => setFormData({ ...formData, password: e.target.value })}
              required
              minLength={6}
            />
          </div>
          <button type="submit" className="btn btn-primary" disabled={submitting}>
            {submitting ? 'Creating...' : 'Create User'}
          </button>
        </form>
      </div>

      {/* ── User list ───────────────────────────────────────────────── */}
      <div className="card">
        <div
          style={{
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            flexWrap: 'wrap',
            gap: 12,
            marginBottom: 16,
          }}
        >
          <h3 className="card-title" style={{ margin: 0 }}>All Users</h3>
          <span className="text-muted" style={{ fontSize: 13 }}>
            {loadingUsers
              ? 'Loading…'
              : hasActiveFilter
              ? `Showing ${filtered.length} of ${users.length}`
              : `${users.length} user${users.length === 1 ? '' : 's'}`}
          </span>
        </div>

        {/* ── Search + filter bar ─────────────────────────────────── */}
        <div
          style={{
            display: 'flex',
            gap: 12,
            flexWrap: 'wrap',
            alignItems: 'center',
            marginBottom: 16,
          }}
        >
          <div style={{ position: 'relative', flex: '1 1 280px', minWidth: 220 }}>
            <Search
              size={16}
              style={{
                position: 'absolute',
                left: 10,
                top: '50%',
                transform: 'translateY(-50%)',
                color: '#64748b',
                pointerEvents: 'none',
              }}
            />
            <input
              type="text"
              className="form-control"
              placeholder="Search by username, email, phone or ID…"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              style={{ paddingLeft: 34, paddingRight: search ? 34 : 12 }}
            />
            {search && (
              <button
                type="button"
                onClick={clearSearch}
                title="Clear search"
                style={{
                  position: 'absolute',
                  right: 6,
                  top: '50%',
                  transform: 'translateY(-50%)',
                  background: 'transparent',
                  border: 'none',
                  cursor: 'pointer',
                  color: '#64748b',
                  padding: 4,
                  display: 'inline-flex',
                  alignItems: 'center',
                }}
              >
                <X size={14} />
              </button>
            )}
          </div>

          <select
            className="form-control"
            value={roleFilter}
            onChange={(e) => setRoleFilter(e.target.value)}
            style={{ flex: '0 0 220px' }}
          >
            <option value="ALL">All Roles</option>
            {Object.values(ROLES).map((r) => (
              <option key={r} value={r}>{ROLE_LABELS[r]}</option>
            ))}
          </select>

          {hasActiveFilter && (
            <button
              type="button"
              className="btn btn-sm btn-secondary"
              onClick={clearAllFilters}
            >
              Clear filters
            </button>
          )}
        </div>

        {/* ── Table or empty state ────────────────────────────────── */}
        {loadingUsers ? (
          <p className="text-muted">Loading users…</p>
        ) : users.length === 0 ? (
          <p className="text-muted">No users found.</p>
        ) : filtered.length === 0 ? (
          <p className="text-muted">
            No users match the current filter. <button
              type="button"
              className="btn btn-sm btn-secondary"
              onClick={clearAllFilters}
              style={{ marginLeft: 8 }}
            >
              Clear filters
            </button>
          </p>
        ) : (
          <>
            <div style={{ overflowX: 'auto' }}>
              <table className="table">
                <thead>
                  <tr>
                    <th>USER ID</th>
                    <th>USERNAME</th>
                    <th>EMAIL</th>
                    <th>PHONE</th>
                    <th>ROLE</th>
                    <th>ACTIONS</th>
                  </tr>
                </thead>
                <tbody>
                  {pageRows.map((u) => (
                    <tr key={u.userId}>
                      <td>#{u.userId}</td>
                      <td><strong>{u.username}</strong></td>
                      <td>{u.email}</td>
                      <td>{u.phone || '—'}</td>
                      <td><Badge status={u.role} label={ROLE_LABELS[u.role] || u.role} /></td>
                      <td>
                        <button
                          className="btn btn-sm btn-secondary"
                          onClick={() => openResetModal(u)}
                          title="Reset this user's password"
                          style={{ display: 'inline-flex', alignItems: 'center', gap: 4 }}
                        >
                          <KeyRound size={14} />
                          Reset Password
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {/* ── Pagination ─────────────────────────────────────── */}
            {totalPages > 1 && (
              <div
                style={{
                  display: 'flex',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                  marginTop: 16,
                  gap: 12,
                  flexWrap: 'wrap',
                }}
              >
                <span className="text-muted" style={{ fontSize: 13 }}>
                  Page {safePage} of {totalPages}
                  {' · '}
                  rows {(safePage - 1) * PAGE_SIZE + 1}
                  {'–'}
                  {Math.min(safePage * PAGE_SIZE, filtered.length)}
                  {' of '}
                  {filtered.length}
                </span>
                <div style={{ display: 'flex', gap: 8 }}>
                  <button
                    type="button"
                    className="btn btn-sm btn-secondary"
                    onClick={() => setPage((p) => Math.max(1, p - 1))}
                    disabled={safePage <= 1}
                    style={{ display: 'inline-flex', alignItems: 'center', gap: 4 }}
                  >
                    <ChevronLeft size={14} /> Prev
                  </button>
                  <button
                    type="button"
                    className="btn btn-sm btn-secondary"
                    onClick={() => setPage((p) => Math.min(totalPages, p + 1))}
                    disabled={safePage >= totalPages}
                    style={{ display: 'inline-flex', alignItems: 'center', gap: 4 }}
                  >
                    Next <ChevronRight size={14} />
                  </button>
                </div>
              </div>
            )}
          </>
        )}
      </div>

      {/* ── Reset password modal ────────────────────────────────────── */}
      <Modal
        isOpen={!!resetTarget}
        onClose={closeResetModal}
        title={resetTarget ? `Reset password — ${resetTarget.username}` : ''}
        size="sm"
      >
        {resetTarget && (
          <form onSubmit={handleResetSubmit}>
            <p className="text-muted" style={{ marginBottom: 16, fontSize: 13 }}>
              {resetTarget.userId === currentUser?.userId
                ? 'You are resetting your own password (admin sudo). No notification will be sent.'
                : `${resetTarget.username} will receive an in-app notification that their password was reset by an administrator.`}
            </p>
            <div className="form-group">
              <label className="form-label">New Password *</label>
              <input
                type="password"
                className="form-control"
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
                required
                minLength={6}
                autoComplete="new-password"
              />
            </div>
            <div className="form-group">
              <label className="form-label">Confirm New Password *</label>
              <input
                type="password"
                className="form-control"
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
                required
                minLength={6}
                autoComplete="new-password"
              />
            </div>
            <div style={{ display: 'flex', gap: 8, justifyContent: 'flex-end' }}>
              <button
                type="button"
                className="btn btn-secondary"
                onClick={closeResetModal}
                disabled={resetting}
              >
                Cancel
              </button>
              <button
                type="submit"
                className="btn btn-primary"
                disabled={resetting}
              >
                {resetting ? 'Resetting…' : 'Reset Password'}
              </button>
            </div>
          </form>
        )}
      </Modal>
    </div>
  );
};

export default Users;
