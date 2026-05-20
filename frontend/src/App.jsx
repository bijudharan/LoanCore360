import React from 'react';
import { Routes, Route, Navigate } from 'react-router-dom';
import { useAuth } from './context/AuthContext';
import { ROLES, ROLE_HOMEPAGE } from './utils/constants';

import ProtectedRoute from './routes/ProtectedRoute';
import RequireCustomerProfile from './routes/RequireCustomerProfile';
import MainLayout from './components/layout/MainLayout';

// Auth pages
import Login from './pages/auth/Login';
import Register from './pages/auth/Register';
import Unauthorized from './pages/auth/Unauthorized';
import NotFound from './pages/NotFound';

// Common pages
import Notifications from './pages/Notifications';
import Profile from './pages/Profile';
import ChangePassword from './pages/ChangePassword';

// Customer pages
import CustomerDashboard from './pages/customer/CustomerDashboard';
import ApplyLoan from './pages/customer/ApplyLoan';
import MyApplications from './pages/customer/MyApplications';
import MyLoans from './pages/customer/MyLoans';
import Repayments from './pages/customer/Repayments';
import MyDocuments from './pages/customer/MyDocuments';

// Branch pages
import BranchDashboard from './pages/branch/BranchDashboard';
import Customers from './pages/branch/Customers';
import Applications from './pages/branch/Applications';
import NewApplication from './pages/branch/NewApplication';
import Documents from './pages/branch/Documents';

// Approver pages
import ApproverDashboard from './pages/approver/ApproverDashboard';
import PendingApprovals from './pages/approver/PendingApprovals';
import CreditAppraisal from './pages/approver/CreditAppraisal';
import DecisionHistory from './pages/approver/DecisionHistory';

// Operations pages
import OperationsDashboard from './pages/operations/OperationsDashboard';
import LoanAccounts from './pages/operations/LoanAccounts';
import Disbursements from './pages/operations/Disbursements';
import OpsRepayments from './pages/operations/OpsRepayments';
import InterestAccrual from './pages/operations/InterestAccrual';

// Collections pages
import CollectionsDashboard from './pages/collections/CollectionsDashboard';
import OverdueAccounts from './pages/collections/OverdueAccounts';
import Buckets from './pages/collections/Buckets';
import ActionLog from './pages/collections/ActionLog';
import Loader from './components/common/Loader';
// Admin pages
import AdminDashboard from './pages/admin/AdminDashboard';
import Products from './pages/admin/Products';
import InterestRules from './pages/admin/InterestRules';
import Charges from './pages/admin/Charges';
import Users from './pages/admin/Users';
import Reports from './pages/admin/Reports';
import AuditLogs from './pages/admin/AuditLogs';

// Shared - GL ledger browser is read-only and used by both Operations and
// Admin. Backend already permits GET for both roles; this page surfaces
// the existing ledgerApi wrappers that were previously orphaned.
import LedgerBrowser from './pages/common/LedgerBrowser';

const HomeRedirect = () => {
  const { user, isAuthenticated, loading } = useAuth();

  if (loading) return <Loader message="Redirecting..." />;
  if (!isAuthenticated) return <Navigate to="/login" replace />;
  return <Navigate to={ROLE_HOMEPAGE[user?.role] || '/login'} replace />;
};

const App = () => {
  return (
    <Routes>
      {/* Public routes */}
      <Route path="/login" element={<Login />} />
      <Route path="/register" element={<Register />} />
      <Route path="/unauthorized" element={<Unauthorized />} />

      {/* Protected routes with layout */}
      <Route
        element={
          <ProtectedRoute>
            <MainLayout />
          </ProtectedRoute>
        }
      >
        {/* Common */}
        <Route path="/notifications" element={<Notifications />} />
        <Route path="/profile" element={<Profile />} />
        <Route path="/change-password" element={<ChangePassword />} />

        {/* Customer */}
        <Route
          path="/customer/*"
          element={
            <ProtectedRoute allowedRoles={[ROLES.CUSTOMER]}>
              <Routes>
                {/* Dashboard is always accessible - it hosts the profile setup form */}
                <Route path="dashboard" element={<CustomerDashboard />} />

                {/* All other customer routes require a completed profile */}
                <Route
                  path="apply"
                  element={
                    <RequireCustomerProfile>
                      <ApplyLoan />
                    </RequireCustomerProfile>
                  }
                />
                <Route
                  path="applications"
                  element={
                    <RequireCustomerProfile>
                      <MyApplications />
                    </RequireCustomerProfile>
                  }
                />
                <Route
                  path="loans"
                  element={
                    <RequireCustomerProfile>
                      <MyLoans />
                    </RequireCustomerProfile>
                  }
                />
                <Route
                  path="repayments"
                  element={
                    <RequireCustomerProfile>
                      <Repayments />
                    </RequireCustomerProfile>
                  }
                />
                <Route
                  path="documents"
                  element={
                    <RequireCustomerProfile>
                      <MyDocuments />
                    </RequireCustomerProfile>
                  }
                />
              </Routes>
            </ProtectedRoute>
          }
        />

        {/* Branch */}
        <Route
          path="/branch/*"
          element={
            <ProtectedRoute allowedRoles={[ROLES.BRANCH_OFFICER]}>
              <Routes>
                <Route path="dashboard" element={<BranchDashboard />} />
                <Route path="customers" element={<Customers />} />
                <Route path="applications" element={<Applications />} />
                <Route path="new-application" element={<NewApplication />} />
                <Route path="documents" element={<Documents />} />
              </Routes>
            </ProtectedRoute>
          }
        />

        {/* Approver */}
        <Route
          path="/approver/*"
          element={
            <ProtectedRoute allowedRoles={[ROLES.APPROVER]}>
              <Routes>
                <Route path="dashboard" element={<ApproverDashboard />} />
                <Route path="pending" element={<PendingApprovals />} />
                <Route path="appraisal" element={<CreditAppraisal />} />
                <Route path="history" element={<DecisionHistory />} />
              </Routes>
            </ProtectedRoute>
          }
        />

        {/* Operations */}
        <Route
          path="/operations/*"
          element={
            <ProtectedRoute allowedRoles={[ROLES.OPERATIONS]}>
              <Routes>
                <Route path="dashboard" element={<OperationsDashboard />} />
                <Route path="accounts" element={<LoanAccounts />} />
                <Route path="disbursements" element={<Disbursements />} />
                <Route path="repayments" element={<OpsRepayments />} />
                <Route path="accruals" element={<InterestAccrual />} />
                <Route path="ledger" element={<LedgerBrowser />} />
              </Routes>
            </ProtectedRoute>
          }
        />

        {/* Collections */}
        <Route
          path="/collections/*"
          element={
            <ProtectedRoute allowedRoles={[ROLES.COLLECTIONS]}>
              <Routes>
                <Route path="dashboard" element={<CollectionsDashboard />} />
                <Route path="overdue" element={<OverdueAccounts />} />
                <Route path="buckets" element={<Buckets />} />
                <Route path="actions" element={<ActionLog />} />
              </Routes>
            </ProtectedRoute>
          }
        />

        {/* Admin */}
        <Route
          path="/admin/*"
          element={
            <ProtectedRoute allowedRoles={[ROLES.ADMIN]}>
              <Routes>
                <Route path="dashboard" element={<AdminDashboard />} />
                <Route path="products" element={<Products />} />
                <Route path="interest-rules" element={<InterestRules />} />
                <Route path="charges" element={<Charges />} />
                <Route path="users" element={<Users />} />
                <Route path="reports" element={<Reports />} />
                <Route path="audit-logs" element={<AuditLogs />} />
                <Route path="ledger" element={<LedgerBrowser />} />
              </Routes>
            </ProtectedRoute>
          }
        />
      </Route>

      {/* Root redirect based on role */}
      <Route path="/" element={<HomeRedirect />} />

      {/* 404 */}
      <Route path="*" element={<NotFound />} />
    </Routes>
  );
};

export default App;
