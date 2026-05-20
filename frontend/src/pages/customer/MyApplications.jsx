import React, { useEffect, useState, useCallback } from 'react';
import { useNavigate, useLocation } from 'react-router-dom';
import { ClipboardList, MessageSquareWarning, Check, Upload, RefreshCw } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { applicationApi } from '../../api/applicationApi';
import { productApi } from '../../api/productApi';
import Loader from '../../components/common/Loader';
import Badge from '../../components/common/Badge';
import EmptyState from '../../components/common/EmptyState';
import { formatCurrency, formatDate } from '../../utils/helpers';
import { toast } from 'react-toastify';

const MyApplications = () => {
  const navigate = useNavigate();
  const location = useLocation();
  const { customerId } = useAuth();
  const [applications, setApplications] = useState([]);
  // productId → name lookup. The backend's LoanApplicationResponse only
  // carries productId, so we fetch the product catalog once and join on the
  // client to show readable names instead of "-".
  const [productMap, setProductMap] = useState({});
  const [loading, setLoading] = useState(true);

  const fetchApps = useCallback(async () => {
    if (!customerId) {
      setApplications([]);
      setLoading(false);
      return;
    }
    setLoading(true);
    try {
      const [data, prodData] = await Promise.all([
        applicationApi.getByCustomer(customerId),
        productApi.getAll().catch(() => []),
      ]);
      const list = Array.isArray(data) ? data : (data?.content || []);
      setApplications(list);

      const prodList = Array.isArray(prodData) ? prodData : (prodData?.content || []);
      const map = {};
      for (const p of prodList) {
        if (p?.productId != null) map[p.productId] = p.name;
      }
      setProductMap(map);
    } catch {
      // handled by axios interceptor
    } finally {
      setLoading(false);
    }
  }, [customerId]);

  // Re-fetch whenever this route is navigated to AND whenever the tab
  // regains focus. Customers often switch tabs to read a status-change
  // notification and come back here expecting the badge to be current;
  // without these, the page would still show stale UNDER_REVIEW long after
  // the approver decided.
  useEffect(() => {
    fetchApps();
  }, [fetchApps, location.key]);

  useEffect(() => {
    const onFocus = () => fetchApps();
    window.addEventListener('focus', onFocus);
    return () => window.removeEventListener('focus', onFocus);
  }, [fetchApps]);

  const handleDelete = async (id) => {
    if (!window.confirm(`Delete draft application #${id}? This can't be undone.`)) {
      return;
    }
    try {
      await applicationApi.delete(id);
      toast.success('Application deleted');
      fetchApps();
    } catch (err) {
      // axios interceptor toasts most errors, but log anything it didn't so
      // bugs like "endpoint missing on client" don't fail silently again.
      console.error('Delete application failed:', err);
    }
  };

  const handleMarkReady = async (id) => {
    if (!window.confirm(
      `Confirm that you've addressed the branch officer's request for application #${id}? ` +
      `They'll review it again once you do.`
    )) {
      return;
    }
    try {
      await applicationApi.markReadyForReview(id);
      toast.success(`Application #${id} sent back to your branch officer for review.`);
      fetchApps();
    } catch (err) {
      console.error('Mark ready failed:', err);
    }
  };

  if (loading) return <Loader />;

  if (!customerId) {
    return (
      <div>
        <div className="page-header">
          <h1 className="page-title">My Applications</h1>
        </div>
        <EmptyState
          icon={<ClipboardList size={28} strokeWidth={1.6} />}
          title="No customer profile yet"
          message="Complete your profile from the dashboard before you can see your applications."
        />
      </div>
    );
  }

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">My Applications</h1>
          <p className="page-subtitle">
            Track all your loan applications. You can only modify or delete
            applications still in <strong>Draft</strong>. Once the branch
            officer submits them, they're locked until the bank gets back to
            you. If the approver returns an application for more info, it
            comes back to <strong>Draft</strong> so you can update it.
          </p>
        </div>
        <button
          className="btn btn-outline"
          onClick={fetchApps}
          title="Re-fetch the latest status for every application"
          style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}
        >
          <RefreshCw size={16} strokeWidth={1.8} />
          Refresh
        </button>
      </div>

      {applications.length === 0 ? (
        <EmptyState
          icon={<ClipboardList size={28} strokeWidth={1.6} />}
          title="No applications yet"
          message="Apply for a loan to get started"
        />
      ) : (
        <div className="table-container">
          <table className="table">
            <thead>
              <tr>
                <th>Application ID</th>
                <th>Product</th>
                <th>Amount</th>
                <th>Tenure</th>
                <th>Applied On</th>
                <th>Status</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {applications.map((app) => {
                const needsResponse =
                  app.status === 'DRAFT' && app.awaitingCustomerResponse;
                return (
                  <React.Fragment key={app.applicationId}>
                    <tr>
                      <td><strong>#{app.applicationId}</strong></td>
                      <td>
                        {app.productName ||
                          productMap[app.productId] ||
                          (app.productId ? `Product #${app.productId}` : '-')}
                      </td>
                      <td>{formatCurrency(app.requestedAmount)}</td>
                      <td>{app.tenureMonths} months</td>
                      <td>{formatDate(app.applicationDate)}</td>
                      <td>
                        <div style={{ display: 'flex', flexDirection: 'column', gap: 4 }}>
                          <Badge status={app.status} />
                          {needsResponse && (
                            <span
                              style={{
                                background: '#ffedd5',
                                color: '#9a3412',
                                border: '1px solid #fed7aa',
                                padding: '2px 8px',
                                borderRadius: 4,
                                fontSize: 11,
                                fontWeight: 600,
                                whiteSpace: 'nowrap',
                              }}
                            >
                              Awaiting your response
                            </span>
                          )}
                        </div>
                      </td>
                      <td style={{ whiteSpace: 'nowrap' }}>
                        {needsResponse ? (
                          <div style={{ display: 'inline-flex', gap: 6 }}>
                            <button
                              className="btn btn-primary btn-sm"
                              onClick={() => navigate(`/customer/documents?applicationId=${app.applicationId}`)}
                              title="Open the My Documents page for this application"
                              style={{ display: 'inline-flex', alignItems: 'center', gap: 4 }}
                            >
                              <Upload size={14} strokeWidth={2.2} />
                              Upload Docs
                            </button>
                            <button
                              className="btn btn-success btn-sm"
                              onClick={() => handleMarkReady(app.applicationId)}
                              title="Confirm you've addressed the branch officer's request"
                              style={{ display: 'inline-flex', alignItems: 'center', gap: 4 }}
                            >
                              <Check size={14} strokeWidth={2.2} />
                              Mark as Ready
                            </button>
                            <button
                              className="btn btn-outline btn-sm"
                              onClick={() => handleDelete(app.applicationId)}
                              title="Delete this draft application"
                            >
                              Delete
                            </button>
                          </div>
                        ) : app.status === 'DRAFT' ? (
                          <div style={{ display: 'inline-flex', gap: 6 }}>
                            <button
                              className="btn btn-primary btn-sm"
                              onClick={() => navigate(`/customer/documents?applicationId=${app.applicationId}`)}
                              title="Open the My Documents page for this application"
                              style={{ display: 'inline-flex', alignItems: 'center', gap: 4 }}
                            >
                              <Upload size={14} strokeWidth={2.2} />
                              Upload Docs
                            </button>
                            <button
                              className="btn btn-danger btn-sm"
                              onClick={() => handleDelete(app.applicationId)}
                              title="Delete this draft application"
                            >
                              Delete
                            </button>
                          </div>
                        ) : (
                          <span className="text-muted" style={{ fontSize: 12 }}>
                            Locked, being processed by the bank
                          </span>
                        )}
                      </td>
                    </tr>
                    {needsResponse && app.remarks && (
                      <tr>
                        <td
                          colSpan={7}
                          style={{
                            background: '#fffbeb',
                            borderTop: '1px solid #fde68a',
                            borderBottom: '1px solid #fde68a',
                            padding: '10px 16px',
                          }}
                        >
                          <div
                            style={{
                              display: 'flex',
                              alignItems: 'flex-start',
                              gap: 10,
                              fontSize: 13,
                              color: '#713f12',
                            }}
                          >
                            <MessageSquareWarning
                              size={16}
                              strokeWidth={2}
                              style={{ flexShrink: 0, marginTop: 2 }}
                            />
                            <div>
                              <strong>Branch officer asked:</strong> {app.remarks}
                              <div style={{ marginTop: 4, fontSize: 12, color: '#92400e' }}>
                                Upload any missing documents from <strong>My Documents</strong>,
                                then click <strong>Mark as Ready</strong> when you're done.
                              </div>
                            </div>
                          </div>
                        </td>
                      </tr>
                    )}
                  </React.Fragment>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
};

export default MyApplications;
