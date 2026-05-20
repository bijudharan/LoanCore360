import React, { useState } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import { authApi } from '../../api/authApi';
import { toast } from 'react-toastify';
import './Auth.css';

// Public self-registration is intentionally Customer-only. Staff users
// (Branch Officer / Credit Approver / Operations Officer / Collections
// Officer / Bank Admin) are provisioned by an existing admin through
// the Admin → Users & Roles page. The backend enforces this: even if
// a malicious client tries to POST role=ADMIN here, the backend ignores
// it and creates a CUSTOMER record.
const Register = () => {
  const navigate = useNavigate();
  const [formData, setFormData] = useState({
    username: '',
    email: '',
    phone: '',
    password: '',
    confirmPassword: '',
  });
  const [loading, setLoading] = useState(false);

  const handleChange = (e) => {
    setFormData({ ...formData, [e.target.name]: e.target.value });
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (formData.password !== formData.confirmPassword) {
      toast.error('Passwords do not match');
      return;
    }
    setLoading(true);
    try {
      const { confirmPassword, ...rest } = formData;
      // Backend will force CUSTOMER regardless, but we send it explicitly
      // so anyone reading the network tab sees an honest payload.
      await authApi.register({ ...rest, role: 'CUSTOMER' });
      toast.success('Registration successful! Please login.');
      navigate('/login');
    } catch {
      // handled by interceptor
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="auth-container">
      <div className="auth-left">
        <div className="auth-brand">
          <div className="auth-logo">L</div>
          <h1>LoanCore360</h1>
        </div>
        <h2>Join LoanCore360</h2>
        <p>Create your account to start managing loans efficiently.</p>
      </div>
      <div className="auth-right">
        <div className="auth-form-wrapper">
          <h2>Create Account</h2>
          <p className="text-muted mb-4">Sign up to get started as a Customer</p>
          <form onSubmit={handleSubmit}>
            <div className="form-group">
              <label className="form-label">Username</label>
              <input
                type="text"
                name="username"
                className="form-control"
                value={formData.username}
                onChange={handleChange}
                required
                placeholder="pick-a-username"
                autoComplete="username"
              />
            </div>
            <div className="form-row">
              <div className="form-group">
                <label className="form-label">Email</label>
                <input
                  type="email"
                  name="email"
                  className="form-control"
                  value={formData.email}
                  onChange={handleChange}
                  required
                />
              </div>
              <div className="form-group">
                <label className="form-label">Phone</label>
                <input
                  type="tel"
                  name="phone"
                  className="form-control"
                  value={formData.phone}
                  onChange={handleChange}
                  required
                />
              </div>
            </div>
            <div className="form-row">
              <div className="form-group">
                <label className="form-label">Password</label>
                <input
                  type="password"
                  name="password"
                  className="form-control"
                  value={formData.password}
                  onChange={handleChange}
                  required
                  minLength={6}
                  autoComplete="new-password"
                />
              </div>
              <div className="form-group">
                <label className="form-label">Confirm</label>
                <input
                  type="password"
                  name="confirmPassword"
                  className="form-control"
                  value={formData.confirmPassword}
                  onChange={handleChange}
                  required
                  autoComplete="new-password"
                />
              </div>
            </div>
            <p className="text-muted" style={{ fontSize: 12, marginTop: 0, marginBottom: 12 }}>
              Bank staff: ask your administrator to provision your account — staff
              roles cannot be self-registered.
            </p>
            <button
              type="submit"
              className="btn btn-primary"
              style={{ width: '100%', marginTop: 8 }}
              disabled={loading}
            >
              {loading ? 'Creating...' : 'Create Account'}
            </button>
          </form>
          <p className="auth-footer">
            Already have an account? <Link to="/login">Sign In</Link>
          </p>
        </div>
      </div>
    </div>
  );
};

export default Register;
