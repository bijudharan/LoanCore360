import React, { createContext, useContext, useState, useEffect } from 'react';
import { authApi } from '../api/authApi';
import { customerApi } from '../api/customerApi';
import { toast } from 'react-toastify';

const AuthContext = createContext(null);

export const AuthProvider = ({ children }) => {
  const [user, setUser] = useState(null);
  const [customerId, setCustomerIdState] = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const stored = localStorage.getItem('user');
    let restoredUser = null;
    if (stored) {
      try {
        restoredUser = JSON.parse(stored);
        setUser(restoredUser);
      } catch {
        localStorage.removeItem('user');
      }
    }
    const storedCid = localStorage.getItem('customerId');
    if (storedCid) {
      setCustomerIdState(parseInt(storedCid));
    } else if (restoredUser?.role === 'CUSTOMER') {
      // No cached customerId but we have a CUSTOMER user - try to resolve it
      // silently so they don't see the profile-setup form again.
      autoResolveCustomer(restoredUser);
    }
    setLoading(false);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const setCustomerId = (id) => {
    if (id) {
      localStorage.setItem('customerId', String(id));
      setCustomerIdState(id);
    } else {
      localStorage.removeItem('customerId');
      setCustomerIdState(null);
    }
  };

  // Best-effort lookup: ask the backend if a customer already exists for this
  // contact info. Backend returns 404 when none exists, which we treat as
  // "not found" (not an error). Returns the customerId if found, else null.
  const tryResolveCustomerId = async (contactInfo) => {
    if (!contactInfo) return null;
    try {
      const customer = await customerApi.getByContactInfo(contactInfo);
      if (customer?.customerId) {
        setCustomerId(customer.customerId);
        return customer.customerId;
      }
      return null;
    } catch {
      // 404 = no existing customer, anything else = treat as not-found too
      return null;
    }
  };

  // Auto-resolve the customerId for a logged-in CUSTOMER user. Tries to match
  // by username (which is usually the same as contactInfo for retail users)
  // and falls back to scanning the customer list for one linked to userId.
  // Called on login and on initial app load if a user is already in storage.
  const autoResolveCustomer = async (userObj) => {
    if (!userObj || userObj.role !== 'CUSTOMER') return null;
    // 1) Try the dedicated lookup by contactInfo (silent 404 if missing).
    const byContact = await tryResolveCustomerId(userObj.username);
    if (byContact) return byContact;
    // 2) Fallback: scan all customers for one linked to this userId.
    try {
      const data = await customerApi.getAll();
      const list = Array.isArray(data) ? data : (data?.content || []);
      const match = list.find((c) => String(c.userId) === String(userObj.userId));
      if (match?.customerId) {
        setCustomerId(match.customerId);
        return match.customerId;
      }
    } catch {
      // ignore - user will just see the setup form
    }
    return null;
  };

  // Decode the JWT payload (no signature check - server already did that).
  // We only need this so the UI can show userId / role without an extra round-trip.
  const decodeJwt = (token) => {
    try {
      const payload = token.split('.')[1];
      const json = atob(payload.replace(/-/g, '+').replace(/_/g, '/'));
      return JSON.parse(json);
    } catch {
      return {};
    }
  };

  const login = async (credentials) => {
    try {
      // Backend (identity-service AuthResponse) returns a FLAT shape:
      //   { token, username, role }
      // We reshape it into the { token, user: {...} } form the UI expects,
      // and pull userId out of the JWT claims (since the response body
      // doesn't include it).
      const data = await authApi.login(credentials);
      const claims = decodeJwt(data.token);
      const userObj = {
        userId: claims.userId,
        id: claims.userId,           // alias - some components read .id
        username: data.username,
        name: data.username,         // backend has no separate display name yet
        role: data.role,
      };
      localStorage.setItem('token', data.token);
      localStorage.setItem('user', JSON.stringify(userObj));
      setUser(userObj);
      // For CUSTOMER users, auto-link any existing customer record so the
      // dashboard doesn't show the profile-setup form on every fresh login.
      autoResolveCustomer(userObj);
      toast.success(`Welcome back, ${userObj.username}!`);
      return userObj;
    } catch (err) {
      throw err;
    }
  };

  const logout = async () => {
    // Hit the backend first so identity-service can write the LOGOUT audit
    // row while the bearer token is still attached. We don't await success -
    // even if the network call fails (or the token already expired), we
    // still want to clear the local session.
    try {
      await authApi.logout();
    } catch {
      // ignore - audit is best-effort
    }
    localStorage.removeItem('token');
    localStorage.removeItem('user');
    localStorage.removeItem('customerId');
    setUser(null);
    setCustomerIdState(null);
    toast.info('Logged out successfully');
  };

  const isAuthenticated = !!user;
  const hasRole = (roles) => {
    if (!user) return false;
    if (Array.isArray(roles)) return roles.includes(user.role);
    return user.role === roles;
  };

  return (
    <AuthContext.Provider
      value={{
        user,
        loading,
        login,
        logout,
        isAuthenticated,
        hasRole,
        customerId,
        setCustomerId,
        tryResolveCustomerId,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
};

export const useAuth = () => {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used within AuthProvider');
  return ctx;
};
