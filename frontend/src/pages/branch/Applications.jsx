import React, { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ClipboardList, MessageSquareWarning, Undo2, MailCheck } from 'lucide-react';
import { applicationApi } from '../../api/applicationApi';
import { approvalApi } from '../../api/approvalApi';
import Loader from '../../components/common/Loader';
import Badge from '../../components/common/Badge';
import EmptyState from '../../components/common/EmptyState';
import Modal from '../../components/common/Modal';
import { formatCurrency, formatDate } from '../../utils/helpers';
import { toast } from 'react-toastify';

// Backend LoanApplicationStatus enum is UPPERCASE / SCREAMING_SNAKE.
// Keep these exactly aligned with the Java enum. "AWAITING_CUSTOMER" is a
// frontend-only pseudo-status: server-side it's still DRAFT with the
// awaitingCustomerResponse=true flag, but the branch officer sees it as a
// distinct filter so they know which drafts are pending their action vs.
// pending the customer's.
const STATUSES = [
  'DRAFT',
  'AWAITING_CUSTOMER',
  'SUBMITTED',
  'UNDER_REVIEW',
  'APPROVED',
  'REJECTED',
];

const STATUS_LABELS = {
  DRAFT: 'Draft (needs capture)',
  AWAITING_CUSTOMER: 'Awaiting Customer Response',
  SUBMITTED: 'Submitted',
  UNDER_REVIEW: 'Under Review',
  APPROVED: 'Approved',
  REJECTED: 'Rejected',
};

const Applications = () => {
  const navigate = useNavigate();
  const [apps, setApps] = useState([]);
  const [loading, setLoading] = useState(true);
  // Default to DRAFT so the branch officer's worklist is front-and-center:
  // these are the applications customers have submitted intent for, and which
  // still need KYC + verification before they go to the approver.
  const [statusFilter, setStatusFilter] = useState('DRAFT');
  // Set of applicationIds the approver previously returned for more info.
  // The "Resubmit to Approver" button only shows on rows in this set so we
  // don't display it on fresh submissions that haven't been reviewed yet.
  const [returnedIds, setReturnedIds] = useState(new Set());

  // "Request More Info" modal state. requestInfoApp is the row being acted on;
  // when null, the modal is closed. requestInfoReason is the textarea content.
  const [requestInfoApp, setRequestInfoApp] = useState(null);
  const [requestInfoReason, setRequestInfoReason] = useState('');
  const [requestInfoSubmitting, setRequestInfoSubmitting] = useState(false);

  const fetchApps = async () => {
    setLoading(true);
    try {
      // Backend returns List<LoanApplicationResponse> wrapped in ApiResponse,
      // and the axios interceptor already unwraps the envelope, so `data` is
      // a plain array. Handle the Page<> case too just in case.
      const data = await applicationApi.getAll();
      const list = Array.isArray(data) ? data : (data?.content || []);
      const filtered = (() => {
        if (!statusFilter) return list;
        if (statusFilter === 'AWAITING_CUSTOMER') {
          // Pseudo-status: DRAFTs the branch officer has returned to the customer
          // and is waiting on a response from.
          return list.filter(
            (a) => a.status === 'DRAFT' && a.awaitingCustomerResponse === true
          );
        }
        if (statusFilter === 'DRAFT') {
          // Default DRAFT view hides applications already returned to the
          // customer - those live under AWAITING_CUSTOMER until the customer
          // responds (uploads a document or edits the application).
          return list.filter(
            (a) => a.status === 'DRAFT' && a.awaitingCustomerResponse !== true
          );
        }
        return list.filter((a) => a.status === statusFilter);
      })();
      setApps(filtered);

      // For every DRAFT row, check whether it has ever been returned by an
      // approver (decision = SentBack on an ApprovalStage). Those rows are
      // ones the customer is now revising after the approver asked for more
      // info - branch officer should treat them slightly differently from
      // brand-new drafts.
      const draftApps = filtered.filter((a) => a.status === 'DRAFT');
      if (draftApps.length > 0) {
        const results = await Promise.all(
          draftApps.map((a) =>
            approvalApi
              .getApprovalHistory(a.applicationId)
              .then((stages) => {
                const arr = Array.isArray(stages) ? stages : stages?.content || [];
                const wasReturned = arr.some((s) => s.decision === 'SentBack');
                return wasReturned ? a.applicationId : null;
              })
              .catch(() => null)
          )
        );
        setReturnedIds(new Set(results.filter(Boolean)));
      } else {
        setReturnedIds(new Set());
      }
    } catch {
      // handled by axios interceptor
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchApps();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [statusFilter]);

  const handleSubmit = async (id) => {
    try {
      await applicationApi.submit(id);
      toast.success('Application submitted for credit approval.');
      fetchApps();
    } catch {
      // handled
    }
  };

  const openRequestInfo = (app) => {
    setRequestInfoApp(app);
    setRequestInfoReason('');
  };

  const closeRequestInfo = () => {
    setRequestInfoApp(null);
    setRequestInfoReason('');
    setRequestInfoSubmitting(false);
  };

  const submitRequestInfo = async () => {
    if (!requestInfoApp) return;
    const trimmed = requestInfoReason.trim();
    if (!trimmed) {
      toast.error('Please describe what the customer needs to provide.');
      return;
    }
    setRequestInfoSubmitting(true);
    try {
      await applicationApi.requestMoreInfo(requestInfoApp.applicationId, trimmed);
      toast.success(
        `Customer notified. Application #${requestInfoApp.applicationId} has been returned for more info.`
      );
      closeRequestInfo();
      fetchApps();
    } catch {
      setRequestInfoSubmitting(false);
    }
  };

  if (loading) return <Loader />;

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Loan Applications</h1>
          <p className="page-subtitle">
            <strong>Drafts</strong> are customer-initiated requests awaiting your
            review. Collect KYC documents, then click <em>Verify &amp; Submit</em>{' '}
            to send the application to a credit approver.
          </p>
        </div>
        <button
          className="btn btn-primary"
          onClick={() => navigate('/branch/new-application')}
        >
          + New Application
        </button>
      </div>

      <div className="card">
        <div className="form-group" style={{ maxWidth: 280 }}>
          <label className="form-label">Filter by Status</label>
          <select
            className="form-control"
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
          >
            <option value="">All</option>
            {STATUSES.map((s) => (
              <option key={s} value={s}>
                {STATUS_LABELS[s]}
              </option>
            ))}
          </select>
        </div>

        {apps.length === 0 ? (
          <EmptyState
            icon={<ClipboardList size={28} strokeWidth={1.6} />}
            title={
              statusFilter === 'DRAFT'
                ? 'No drafts waiting'
                : 'No applications found'
            }
            message={
              statusFilter === 'DRAFT'
                ? 'New customer requests will appear here.'
                : undefined
            }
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
                  <th>Date</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {apps.map((a) => (
                  <tr key={a.applicationId}>
                    <td>#{a.applicationId}</td>
                    <td><strong>{a.customerName || `Customer #${a.customerId}`}</strong></td>
                    <td>{a.productName || `Product #${a.productId}`}</td>
                    <td>{formatCurrency(a.requestedAmount)}</td>
                    <td>{a.tenureMonths} mo</td>
                    <td>{formatDate(a.applicationDate)}</td>
                    <td><Badge status={a.status} /></td>
                    <td style={{ whiteSpace: 'nowrap' }}>
                      {a.status === 'DRAFT' && a.awaitingCustomerResponse && (
                        <span
                          style={{
                            background: '#ffedd5',
                            color: '#9a3412',
                            border: '1px solid #fed7aa',
                            padding: '4px 10px',
                            borderRadius: 4,
                            fontSize: 12,
                            fontWeight: 600,
                            display: 'inline-flex',
                            alignItems: 'center',
                            gap: 6,
                          }}
                          title="You've asked the customer for more info. The application will return to your active queue when they upload a document or edit it."
                        >
                          <MailCheck size={14} strokeWidth={2} />
                          Awaiting Customer
                        </span>
                      )}
                      {a.status === 'DRAFT' && !a.awaitingCustomerResponse && (
                        <div style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
                          {returnedIds.has(a.applicationId) && (
                            <span
                              style={{
                                background: '#fef3c7',
                                color: '#92400e',
                                border: '1px solid #fde68a',
                                padding: '2px 8px',
                                borderRadius: 4,
                                fontSize: 11,
                                fontWeight: 600,
                                display: 'inline-flex',
                                alignItems: 'center',
                                gap: 4,
                              }}
                              title="Approver returned this for more info. Customer is revising it."
                            >
                              <Undo2 size={12} strokeWidth={2} /> Returned
                            </span>
                          )}
                          <button
                            className="btn btn-success btn-sm"
                            onClick={() => handleSubmit(a.applicationId)}
                            title={
                              returnedIds.has(a.applicationId)
                                ? 'Customer addressed the gaps. Resubmit to credit approver'
                                : 'Mark KYC verified and submit to credit approver'
                            }
                          >
                            Verify &amp; Submit
                          </button>
                          <button
                            className="btn btn-warning btn-sm"
                            onClick={() => openRequestInfo(a)}
                            title="Tell the customer what's missing before you can submit"
                            style={{ display: 'inline-flex', alignItems: 'center', gap: 4 }}
                          >
                            <MessageSquareWarning size={14} strokeWidth={2} />
                            Request More Info
                          </button>
                        </div>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      <Modal
        isOpen={!!requestInfoApp}
        onClose={closeRequestInfo}
        title={
          requestInfoApp
            ? `Request more info for Application #${requestInfoApp.applicationId}`
            : 'Request more info'
        }
      >
        <p className="text-muted" style={{ fontSize: 13, marginTop: 0 }}>
          Tell the customer exactly what's missing. They'll see this message in their
          notifications and on the application's remarks. The application stays in
          Draft so they can address it and you can review again.
        </p>
        <div className="form-group">
          <label className="form-label">Reason / what's needed *</label>
          <textarea
            className="form-control"
            rows={4}
            maxLength={500}
            value={requestInfoReason}
            onChange={(e) => setRequestInfoReason(e.target.value)}
            placeholder="e.g. Please upload your last 3 months of salary slips. The address proof you provided was illegible."
            autoFocus
          />
          <small className="text-muted" style={{ fontSize: 12 }}>
            {requestInfoReason.length} / 500
          </small>
        </div>
        <div className="flex gap-2" style={{ justifyContent: 'flex-end' }}>
          <button
            type="button"
            className="btn btn-outline"
            onClick={closeRequestInfo}
            disabled={requestInfoSubmitting}
          >
            Cancel
          </button>
          <button
            type="button"
            className="btn btn-warning"
            onClick={submitRequestInfo}
            disabled={requestInfoSubmitting || !requestInfoReason.trim()}
          >
            {requestInfoSubmitting ? 'Sending…' : 'Send to Customer'}
          </button>
        </div>
      </Modal>
    </div>
  );
};

export default Applications;
