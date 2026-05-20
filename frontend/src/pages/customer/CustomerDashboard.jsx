import React, { useEffect, useState, useCallback } from 'react';
import { useNavigate, useLocation } from 'react-router-dom';
import { AlertTriangle, FilePlus, Clock, CheckCircle2, Wallet, XCircle, Ban } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { applicationApi } from '../../api/applicationApi';
import StatCard from '../../components/common/StatCard';
import Loader from '../../components/common/Loader';
import Badge from '../../components/common/Badge';
import CustomerSetup from '../../components/common/CustomerSetup';
import { formatCurrency, formatCurrencyCompact, formatDate, formatStatusLabel } from '../../utils/helpers';
import { APPLICATION_STATUS } from '../../utils/constants';

const CustomerDashboard = () => {
  const { customerId } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const profileRequired = location.state?.profileRequired === true;
  const [applications, setApplications] = useState([]);
  const [loading, setLoading] = useState(true);

  const fetchAll = useCallback(async () => {
    if (!customerId) {
      setLoading(false);
      return;
    }
    setLoading(true);
    try {
      const apps = await applicationApi.getByCustomer(customerId);
      setApplications(apps || []);
    } catch {
      setApplications([]);
    } finally {
      setLoading(false);
    }
  }, [customerId]);

  useEffect(() => {
    fetchAll();
  }, [fetchAll]);

  if (!customerId) {
    return (
      <div>
        <div className="page-header">
          <h1 className="page-title">My Dashboard</h1>
        </div>
        {profileRequired && (
          <div
            style={{
              background: '#fef9c3',
              border: '1px solid #fde047',
              borderRadius: 8,
              padding: '12px 16px',
              marginBottom: 16,
              display: 'flex',
              alignItems: 'center',
              gap: 10,
              fontSize: 14,
              color: '#713f12',
            }}
          >
            <AlertTriangle size={18} strokeWidth={2} style={{ flexShrink: 0 }} />
            <span>
              <strong>Profile required.</strong> Please complete your customer profile below before
              you can apply for loans or view your applications.
            </span>
          </div>
        )}
        <CustomerSetup onComplete={fetchAll} />
      </div>
    );
  }

  if (loading) return <Loader />;

  // Customer is BLACKLISTED if any application carries that status flag.
  // The backend sets it on the Customer entity (single source of truth) and
  // every LoanApplicationResponse now includes a customerStatus snapshot,
  // so reading any element works. A blacklisted customer cannot apply for
  // new loans or mark drafts ready - the backend enforces those rules too,
  // we surface a clear banner here so the user understands why.
  const blacklisted = applications.some(
    (a) => (a.customerStatus || '').toUpperCase() === 'BLACKLISTED'
  );

  const draft = applications.filter((a) => a.status === APPLICATION_STATUS.DRAFT).length;
  const submitted = applications.filter(
    (a) => a.status === APPLICATION_STATUS.SUBMITTED || a.status === APPLICATION_STATUS.UNDER_REVIEW
  ).length;
  const approved = applications.filter((a) => a.status === APPLICATION_STATUS.APPROVED).length;
  const rejected = applications.filter((a) => a.status === APPLICATION_STATUS.REJECTED).length;
  const totalRequested = applications
    .filter((a) => a.status === APPLICATION_STATUS.APPROVED)
    .reduce((s, a) => s + Number(a.requestedAmount || 0), 0);

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">My Dashboard</h1>
          <p className="page-subtitle">Manage your loan applications</p>
        </div>
        <button
          className="btn btn-primary"
          onClick={() => navigate('/customer/apply')}
          disabled={blacklisted}
          title={
            blacklisted
              ? 'Your account is blacklisted. Resolve your existing NPA loan before applying.'
              : ''
          }
        >
          + Apply for New Loan
        </button>
      </div>

      {blacklisted && (
        <div
          style={{
            background: '#fef2f2',
            border: '1px solid #fca5a5',
            borderRadius: 8,
            padding: '14px 18px',
            marginBottom: 16,
            display: 'flex',
            alignItems: 'flex-start',
            gap: 12,
            fontSize: 14,
            color: '#991b1b',
          }}
        >
          <Ban size={20} strokeWidth={2} style={{ flexShrink: 0, marginTop: 2 }} />
          <div>
            <strong>Your account is currently blacklisted.</strong>
            <div style={{ marginTop: 4, fontSize: 13 }}>
              One of your loans was classified as a Non-Performing Asset
              (more than 90 days overdue). Until the underlying NPA is
              resolved, you cannot apply for new loans, draft applications,
              or have new loan accounts booked on your behalf. Please clear
              the overdue amount or contact your branch officer to discuss
              a restructuring plan.
            </div>
          </div>
        </div>
      )}

      <div className="stats-grid">
        <StatCard label="Draft" value={draft} icon={<FilePlus size={22} strokeWidth={1.7} />} />
        <StatCard label="In Review" value={submitted} icon={<Clock size={22} strokeWidth={1.7} />} type="warning" />
        <StatCard label="Approved" value={approved} icon={<CheckCircle2 size={22} strokeWidth={1.7} />} type="success" />
        <StatCard
          label="Approved Loan Value"
          value={formatCurrencyCompact(totalRequested)}
          icon={<Wallet size={22} strokeWidth={1.7} />}
        />
        <StatCard label="Rejected" value={rejected} icon={<XCircle size={22} strokeWidth={1.7} />} type="danger" />
      </div>

      <div className="card">
        <div className="flex-between mb-4">
          <h3 className="card-title">Recent Applications</h3>
          <button className="btn btn-outline btn-sm" onClick={() => navigate('/customer/applications')}>
            View All
          </button>
        </div>
        {applications.length === 0 ? (
          <p className="text-muted">No applications yet. Click "Apply for New Loan" to get started.</p>
        ) : (
          <div className="table-container">
            <table className="table">
              <thead>
                <tr>
                  <th>Application ID</th>
                  <th>Amount</th>
                  <th>Tenure</th>
                  <th>Date</th>
                  <th>Status</th>
                </tr>
              </thead>
              <tbody>
                {applications.slice(0, 5).map((app) => (
                  <tr key={app.applicationId}>
                    <td>#{app.applicationId}</td>
                    <td>{formatCurrency(app.requestedAmount)}</td>
                    <td>{app.tenureMonths} months</td>
                    <td>{formatDate(app.applicationDate)}</td>
                    <td><Badge status={app.status} label={formatStatusLabel(app.status)} /></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
};

export default CustomerDashboard;
