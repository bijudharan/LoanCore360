import React, { useEffect, useState, useCallback } from 'react';
import { useNavigate, useLocation } from 'react-router-dom';
import { Clock, Wallet, Gem, RefreshCw } from 'lucide-react';
import { applicationApi } from '../../api/applicationApi';
import StatCard from '../../components/common/StatCard';
import Loader from '../../components/common/Loader';
import Badge from '../../components/common/Badge';
import { formatCurrency, formatCurrencyCompact, formatDate, formatStatusLabel } from '../../utils/helpers';
import { APPLICATION_STATUS } from '../../utils/constants';

const ApproverDashboard = () => {
  const navigate = useNavigate();
  const location = useLocation();
  const [pending, setPending] = useState([]);
  const [loading, setLoading] = useState(true);

  // Wrapped in useCallback so the focus + location.key effects below have a
  // stable reference. Previously only the mount-only useEffect existed,
  // which meant after the approver decided on an app and came back here
  // the same row would still be in the table - the Review button on a
  // stale entry then navigated to a screen where the decision was already
  // recorded, making it look like the button "wasn't working."
  const fetchPending = useCallback(async () => {
    try {
      const [submitted, underReview] = await Promise.all([
        applicationApi.getByStatus(APPLICATION_STATUS.SUBMITTED).catch(() => []),
        applicationApi.getByStatus(APPLICATION_STATUS.UNDER_REVIEW).catch(() => []),
      ]);
      setPending([...(submitted || []), ...(underReview || [])]);
    } catch {
      setPending([]);
    } finally {
      setLoading(false);
    }
  }, []);

  // Re-fetch on every navigation to /approver/dashboard (location.key
  // changes) so coming back here from /approver/appraisal always shows
  // fresh rows. The mount-only fetch is gone.
  useEffect(() => {
    fetchPending();
  }, [fetchPending, location.key]);

  // Catch the case where the approver decided in another tab, browser
  // session, or another approver acted concurrently. Refresh as soon as
  // this tab is focused again.
  useEffect(() => {
    const onFocus = () => fetchPending();
    window.addEventListener('focus', onFocus);
    return () => window.removeEventListener('focus', onFocus);
  }, [fetchPending]);

  if (loading) return <Loader />;

  const totalAmount = pending.reduce((s, p) => s + Number(p.requestedAmount || 0), 0);
  const highValue = pending.filter((p) => Number(p.requestedAmount) > 1000000).length;

  // Helper for the Review action. Pulled out of the inline arrow handler so
  // the button has a clean, stable click target - inline arrows inside
  // table rows occasionally caused phantom "click doesn't fire" reports
  // when paired with hover overlays from elsewhere on the page.
  const openReview = (applicationId) => {
    if (!applicationId) return;
    navigate(`/approver/appraisal?id=${applicationId}`);
  };

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Approver Dashboard</h1>
          <p className="page-subtitle">Review and approve loan applications</p>
        </div>
        <button
          type="button"
          className="btn btn-outline"
          onClick={fetchPending}
          title="Re-fetch the latest pending applications"
          style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}
        >
          <RefreshCw size={16} strokeWidth={1.8} />
          Refresh
        </button>
      </div>

      <div className="stats-grid">
        <StatCard label="Pending Approvals" value={pending.length} icon={<Clock size={22} strokeWidth={1.7} />} type="warning" />
        <StatCard label="Total Pending Value" value={formatCurrencyCompact(totalAmount)} icon={<Wallet size={22} strokeWidth={1.7} />} />
        <StatCard label="High Value (>10L)" value={highValue} icon={<Gem size={22} strokeWidth={1.7} />} type="danger" />
      </div>

      <div className="card">
        <div className="flex-between mb-4">
          <h3 className="card-title">Pending Applications</h3>
          <button
            type="button"
            className="btn btn-outline btn-sm"
            onClick={() => navigate('/approver/pending')}
          >
            View All
          </button>
        </div>
        {pending.length === 0 ? (
          <p className="text-muted">No pending applications.</p>
        ) : (
          <div className="table-container">
            <table className="table">
              <thead>
                <tr>
                  <th>App ID</th>
                  <th>Customer</th>
                  <th>Amount</th>
                  <th>Tenure</th>
                  <th>Submitted</th>
                  <th>Status</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                {pending.slice(0, 8).map((a) => (
                  <tr
                    key={a.applicationId}
                    onClick={() => openReview(a.applicationId)}
                    style={{ cursor: 'pointer' }}
                    title="Click anywhere on this row to review this application"
                  >
                    <td>#{a.applicationId}</td>
                    <td><strong>{a.customerName || `#${a.customerId}`}</strong></td>
                    <td>{formatCurrency(a.requestedAmount)}</td>
                    <td>{a.tenureMonths} mo</td>
                    <td>{formatDate(a.applicationDate)}</td>
                    <td><Badge status={a.status} label={formatStatusLabel(a.status)} /></td>
                    <td onClick={(e) => e.stopPropagation()}>
                      <button
                        type="button"
                        className="btn btn-primary btn-sm"
                        onClick={() => openReview(a.applicationId)}
                      >
                        Review
                      </button>
                    </td>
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

export default ApproverDashboard;
