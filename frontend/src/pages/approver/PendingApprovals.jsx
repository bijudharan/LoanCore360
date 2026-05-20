import React, { useEffect, useState, useCallback } from 'react';
import { useNavigate, useLocation } from 'react-router-dom';
import { CheckCircle2, RefreshCw } from 'lucide-react';
import { applicationApi } from '../../api/applicationApi';
import Loader from '../../components/common/Loader';
import Badge from '../../components/common/Badge';
import EmptyState from '../../components/common/EmptyState';
import { formatCurrency, formatDate, formatStatusLabel } from '../../utils/helpers';
import { APPLICATION_STATUS } from '../../utils/constants';

const PendingApprovals = () => {
  const navigate = useNavigate();
  const location = useLocation();
  const [apps, setApps] = useState([]);
  const [loading, setLoading] = useState(true);

  // Only UNDER_REVIEW belongs in the approver's queue. Applications returned
  // by the approver flip back to DRAFT and are owned by the customer until
  // they're resubmitted; approved/rejected leave the queue permanently. So
  // we re-fetch on every visit (location key change) AND every time the
  // window regains focus, so an approver who decides in one tab sees the
  // queue update in another without a manual reload.
  const fetchPending = useCallback(async () => {
    try {
      const data = await applicationApi.getByStatus(APPLICATION_STATUS.UNDER_REVIEW);
      setApps(Array.isArray(data) ? data : (data?.content || []));
    } catch {
      setApps([]);
    } finally {
      setLoading(false);
    }
  }, []);

  // Re-fetch whenever the user lands on /approver/pending. `location.key`
  // changes on every navigation event - including navigating from
  // /approver/appraisal back here after a decision - so stale rows
  // from a previous decision can't linger.
  useEffect(() => {
    fetchPending();
  }, [fetchPending, location.key]);

  // Catch the case where the approver decided in another tab: bring the
  // current tab back into sync the moment it regains focus.
  useEffect(() => {
    const onFocus = () => fetchPending();
    window.addEventListener('focus', onFocus);
    return () => window.removeEventListener('focus', onFocus);
  }, [fetchPending]);

  if (loading) return <Loader />;

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Pending Approvals</h1>
          <p className="page-subtitle">
            Applications under review. Approved, rejected, and returned
            applications drop off this list automatically the moment the
            decision is recorded.
          </p>
        </div>
        <button
          className="btn btn-outline"
          onClick={fetchPending}
          title="Re-fetch the latest UNDER_REVIEW applications"
          style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}
        >
          <RefreshCw size={16} strokeWidth={1.8} />
          Refresh
        </button>
      </div>

      {apps.length === 0 ? (
        <EmptyState
          icon={<CheckCircle2 size={28} strokeWidth={1.6} />}
          title="All caught up!"
          message="No pending approvals."
        />
      ) : (
        <div className="table-container">
          <table className="table">
            <thead>
              <tr>
                <th>App ID</th>
                <th>Customer</th>
                <th>Product</th>
                <th>Amount</th>
                <th>Tenure</th>
                <th>Submitted</th>
                <th>Status</th>
                <th>Action</th>
              </tr>
            </thead>
            <tbody>
              {apps.map((a) => (
                <tr key={a.applicationId}>
                  <td>#{a.applicationId}</td>
                  <td><strong>{a.customerName || `#${a.customerId}`}</strong></td>
                  <td>{a.productName || `#${a.productId}`}</td>
                  <td>{formatCurrency(a.requestedAmount)}</td>
                  <td>{a.tenureMonths} mo</td>
                  <td>{formatDate(a.applicationDate)}</td>
                  <td><Badge status={a.status} label={formatStatusLabel(a.status)} /></td>
                  <td>
                    <button
                      className="btn btn-primary btn-sm"
                      onClick={() => navigate(`/approver/appraisal?id=${a.applicationId}`)}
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
  );
};

export default PendingApprovals;
