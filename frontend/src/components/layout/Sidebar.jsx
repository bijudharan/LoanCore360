import React from 'react';
import { NavLink } from 'react-router-dom';
import {
  LayoutDashboard,
  FileText,
  FilePlus,
  Files,
  Wallet,
  CreditCard,
  Users,
  ClipboardList,
  Clock,
  BarChart3,
  History,
  Briefcase,
  Send,
  TrendingUp,
  AlertTriangle,
  Phone,
  Landmark,
  Receipt,
  UserCog,
  Search,
  Lock,
  BookOpen,
} from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { ROLES } from '../../utils/constants';
import './Sidebar.css';

const I = (Icon) => <Icon size={18} strokeWidth={1.8} />;

const MENU_BY_ROLE = {
  [ROLES.CUSTOMER]: [
    { path: '/customer/dashboard', label: 'Dashboard', icon: I(LayoutDashboard) },
    { path: '/customer/apply', label: 'Apply for Loan', icon: I(FilePlus), requiresProfile: true },
    { path: '/customer/applications', label: 'My Applications', icon: I(ClipboardList), requiresProfile: true },
    { path: '/customer/documents', label: 'My Documents', icon: I(Files), requiresProfile: true },
    { path: '/customer/loans', label: 'My Loans', icon: I(Wallet), requiresProfile: true },
    { path: '/customer/repayments', label: 'Repayments', icon: I(CreditCard), requiresProfile: true },
  ],
  [ROLES.BRANCH_OFFICER]: [
    { path: '/branch/dashboard', label: 'Dashboard', icon: I(LayoutDashboard) },
    { path: '/branch/customers', label: 'Customers', icon: I(Users) },
    { path: '/branch/applications', label: 'Applications', icon: I(ClipboardList) },
    { path: '/branch/new-application', label: 'New Application', icon: I(FilePlus) },
    { path: '/branch/documents', label: 'Documents', icon: I(Files) },
  ],
  [ROLES.APPROVER]: [
    { path: '/approver/dashboard', label: 'Dashboard', icon: I(LayoutDashboard) },
    { path: '/approver/pending', label: 'Pending Approvals', icon: I(Clock) },
    { path: '/approver/appraisal', label: 'Credit Appraisal', icon: I(BarChart3) },
    { path: '/approver/history', label: 'Decision History', icon: I(History) },
  ],
  [ROLES.OPERATIONS]: [
    { path: '/operations/dashboard', label: 'Dashboard', icon: I(LayoutDashboard) },
    { path: '/operations/accounts', label: 'Loan Accounts', icon: I(Briefcase) },
    { path: '/operations/disbursements', label: 'Disbursements', icon: I(Send) },
    { path: '/operations/repayments', label: 'Repayments', icon: I(CreditCard) },
    { path: '/operations/accruals', label: 'Interest Accrual', icon: I(TrendingUp) },
    { path: '/operations/ledger', label: 'GL Ledger', icon: I(BookOpen) },
  ],
  [ROLES.COLLECTIONS]: [
    { path: '/collections/dashboard', label: 'Dashboard', icon: I(LayoutDashboard) },
    { path: '/collections/overdue', label: 'Overdue Accounts', icon: I(AlertTriangle) },
    { path: '/collections/buckets', label: 'Buckets', icon: I(BarChart3) },
    { path: '/collections/actions', label: 'Action Log', icon: I(Phone) },
  ],
  [ROLES.ADMIN]: [
    { path: '/admin/dashboard', label: 'Dashboard', icon: I(LayoutDashboard) },
    { path: '/admin/products', label: 'Loan Products', icon: I(Landmark) },
    { path: '/admin/interest-rules', label: 'Interest Rules', icon: I(TrendingUp) },
    { path: '/admin/charges', label: 'Charges', icon: I(Receipt) },
    { path: '/admin/users', label: 'Users & Roles', icon: I(UserCog) },
    { path: '/admin/ledger', label: 'GL Ledger', icon: I(BookOpen) },
    { path: '/admin/reports', label: 'Reports', icon: I(BarChart3) },
    { path: '/admin/audit-logs', label: 'Audit Logs', icon: I(Search) },
  ],
};

const Sidebar = () => {
  const { user, customerId } = useAuth();
  const menuItems = (user && MENU_BY_ROLE[user.role]) || [];

  return (
    <aside className="sidebar">
      <div className="sidebar-brand">
        <div className="brand-logo">L</div>
        <div>
          <div className="brand-name">LoanCore360</div>
          <div className="brand-tag">Banking Suite</div>
        </div>
      </div>
      <nav className="sidebar-nav">
        {menuItems.map((item) => {
          const isLocked = item.requiresProfile && !customerId;

          if (isLocked) {
            return (
              <span
                key={item.path}
                className="nav-item nav-item--locked"
                title="Complete your customer profile to access this feature"
              >
                <span className="nav-icon" aria-hidden="true">{item.icon}</span>
                <span>{item.label}</span>
                <Lock size={13} strokeWidth={2} style={{ marginLeft: 'auto', opacity: 0.5 }} />
              </span>
            );
          }

          return (
            <NavLink
              key={item.path}
              to={item.path}
              className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`}
            >
              <span className="nav-icon" aria-hidden="true">{item.icon}</span>
              <span>{item.label}</span>
            </NavLink>
          );
        })}
      </nav>
    </aside>
  );
};

export default Sidebar;
