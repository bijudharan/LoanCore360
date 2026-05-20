import React, { useEffect, useState } from 'react';
import { CheckCircle2, Check, Send, MessageSquare, RefreshCw } from 'lucide-react';
import { collectionsApi } from '../../api/collectionsApi';
import Loader from '../../components/common/Loader';
import Badge from '../../components/common/Badge';
import EmptyState from '../../components/common/EmptyState';
import Modal from '../../components/common/Modal';
import { formatCurrency } from '../../utils/helpers';
import { toast } from 'react-toastify';

// Quick-pick templates the officer can drop into the message box, so they
// don't have to start from a blank text area for the common cases.
const NOTIFICATION_TEMPLATES = [
  {
    label: 'Friendly reminder',
    body:
      'Hello, this is a reminder from your bank that your EMI is overdue. '
      + 'Please clear the outstanding amount at the earliest to avoid '
      + 'further penalties. Reach out if you need assistance.',
  },
  {
    label: 'Strong reminder (60+ DPD)',
    body:
      'Your loan account is now significantly overdue. Continued non-payment '
      + 'will impact your credit score and may lead to recovery proceedings. '
      + 'Please contact your branch immediately to discuss repayment options.',
  },
  {
    label: 'NPA notice',
    body:
      'Your loan has been classified as a Non-Performing Asset. To restore '
      + 'your account, please clear the full overdue amount or contact the '
      + 'branch to negotiate a restructuring plan.',
  },
];

const OverdueAccounts = () => {
  const [accounts, setAccounts] = useState([]);
  const [loading, setLoading] = useState(true);
  const [bucketFilter, setBucketFilter] = useState('');
  const [selected, setSelected] = useState(null);
  const [showAction, setShowAction] = useState(false);
  const [showNotify, setShowNotify] = useState(false);
  const [formData, setFormData] = useState({
    actionType: 'CALL',
    notes: '',
  });
  const [notifyMessage, setNotifyMessage] = useState('');
  const [submittingNotify, setSubmittingNotify] = useState(false);

  const fetch = async () => {
    try {
      const data = await collectionsApi.getOverdueAccounts();
      setAccounts(Array.isArray(data) ? data : (data?.content || data?.accounts || []));
    } catch {
      // handled
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetch();
  }, []);

  const handleAction = async (e) => {
    e.preventDefault();
    try {
      await collectionsApi.recordAction(selected.loanId, {
        ...formData,
        actionDate: new Date().toISOString(),
      });
      toast.success('Action recorded');
      setShowAction(false);
      setFormData({ actionType: 'CALL', notes: '' });
      fetch();
    } catch {
      // handled
    }
  };

  // Re-pull the schedule from loan-servicing, recompute DPD, and update the
  // bucket / status. This is what the Collections officer reaches for when
  // the customer says "I paid yesterday, why am I still on your list?" -
  // it forces an immediate refresh without waiting for the dashboard's
  // own auto-sync to run. Backend: POST /api/collections/sync-status/{loanId}.
  const handleRefreshDpd = async (loanId) => {
    try {
      await collectionsApi.updateBucket(loanId);
      toast.success(`DPD refreshed for loan #${loanId}.`);
      fetch();
    } catch {
      // handled by axios interceptor
    }
  };

  const handleResolve = async (loanId) => {
    if (!window.confirm(
      `Mark loan #${loanId} as resolved? This clears the delinquency record and returns the account to current.`
    )) {
      return;
    }
    try {
      await collectionsApi.resolve(loanId);
      toast.success(`Loan #${loanId} marked resolved.`);
      fetch();
    } catch {
      // handled
    }
  };

  const openNotify = (account) => {
    setSelected(account);
    setNotifyMessage('');
    setShowNotify(true);
  };

  const handleNotify = async (e) => {
    e.preventDefault();
    const trimmed = notifyMessage.trim();
    if (!trimmed) {
      toast.error('Write a message before sending.');
      return;
    }
    if (trimmed.length > 500) {
      toast.error('Message must be 500 characters or fewer.');
      return;
    }
    setSubmittingNotify(true);
    try {
      await collectionsApi.notify(selected.loanId, trimmed);
      toast.success(`Message sent to ${selected.customerName || 'customer'}.`);
      setShowNotify(false);
      setNotifyMessage('');
      fetch();
    } catch {
      // handled by axios interceptor (shows backend error toast)
    } finally {
      setSubmittingNotify(false);
    }
  };

  if (loading) return <Loader />;

  const filtered = bucketFilter
    ? accounts.filter((a) => a.currentBucket === bucketFilter)
    : accounts;

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Overdue Accounts</h1>
          <p className="page-subtitle">
            Customers fall off this list automatically once every installment
            is paid. Use Notify to reach out, Record Action to log a call /
            visit / notice, or Resolve to manually mark a delinquency cleared.
          </p>
        </div>
      </div>

      <div className="card">
        <div className="form-group" style={{ maxWidth: 250 }}>
          <label className="form-label">Filter by Bucket</label>
          <select
            className="form-control"
            value={bucketFilter}
            onChange={(e) => setBucketFilter(e.target.value)}
          >
            <option value="">All Buckets</option>
            <option value="0-30">0-30 Days</option>
            <option value="31-60">31-60 Days</option>
            <option value="61-90">61-90 Days</option>
            <option value="90+">90+ Days (NPA)</option>
          </select>
        </div>

        {filtered.length === 0 ? (
          <EmptyState
            icon={<CheckCircle2 size={28} strokeWidth={1.6} />}
            title="No overdue accounts"
            message="Every loan is current. Customers are auto-removed from this list once their schedule is fully repaid."
          />
        ) : (
          <div className="table-container">
            <table className="table">
              <thead>
                <tr>
                  <th>Loan No.</th>
                  <th>Customer</th>
                  <th>DPD</th>
                  <th>Bucket</th>
                  <th>Overdue</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {filtered.map((a) => (
                  <tr key={a.loanId}>
                    <td><strong>LN-{a.loanId}</strong></td>
                    <td>{a.customerName || '-'}</td>
                    <td>{a.dpd}</td>
                    <td>
                      <Badge
                        status={a.currentBucket === '90+' ? 'NPA' : 'Overdue'}
                        label={a.currentBucket}
                      />
                    </td>
                    <td>{formatCurrency(a.overdueAmount || 0)}</td>
                    <td>
                      <Badge status={a.accountStatus} />
                    </td>
                    <td style={{ whiteSpace: 'nowrap' }}>
                      <div style={{ display: 'inline-flex', gap: 6 }}>
                        <button
                          className="btn btn-outline btn-sm"
                          onClick={() => handleRefreshDpd(a.loanId)}
                          title="Recompute DPD and bucket from the current schedule"
                          style={{ display: 'inline-flex', alignItems: 'center', gap: 4 }}
                        >
                          <RefreshCw size={14} strokeWidth={1.8} />
                          Refresh DPD
                        </button>
                        <button
                          className="btn btn-outline btn-sm"
                          onClick={() => openNotify(a)}
                          title="Send a custom message to this customer"
                          style={{ display: 'inline-flex', alignItems: 'center', gap: 4 }}
                        >
                          <Send size={14} strokeWidth={1.8} />
                          Notify
                        </button>
                        <button
                          className="btn btn-primary btn-sm"
                          onClick={() => {
                            setSelected(a);
                            setShowAction(true);
                          }}
                          style={{ display: 'inline-flex', alignItems: 'center', gap: 4 }}
                        >
                          <MessageSquare size={14} strokeWidth={1.8} />
                          Record Action
                        </button>
                        <button
                          className="btn btn-success btn-sm"
                          onClick={() => handleResolve(a.loanId)}
                          title="Mark this delinquency resolved (customer caught up)"
                          style={{ display: 'inline-flex', alignItems: 'center', gap: 4 }}
                        >
                          <Check size={14} strokeWidth={2.2} />
                          Resolve
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      <Modal
        isOpen={showAction}
        onClose={() => setShowAction(false)}
        title={`Record Collection Action - LN-${selected?.loanId}`}
      >
        <form onSubmit={handleAction}>
          <div className="form-group">
            <label className="form-label">Action Type *</label>
            <select
              className="form-control"
              value={formData.actionType}
              onChange={(e) => setFormData({ ...formData, actionType: e.target.value })}
            >
              <option value="CALL">Phone Call</option>
              <option value="VISIT">Field Visit</option>
              <option value="EMAIL">Email</option>
              <option value="NOTICE">Legal Notice</option>
            </select>
          </div>
          <div className="form-group">
            <label className="form-label">Notes *</label>
            <textarea
              className="form-control"
              rows="4"
              value={formData.notes}
              onChange={(e) => setFormData({ ...formData, notes: e.target.value })}
              placeholder="Describe the conversation/action taken..."
              required
            />
          </div>
          <button type="submit" className="btn btn-primary">Save Action</button>
        </form>
      </Modal>

      {/* Notify modal - free-form text the customer receives in their
          Notifications page. Templates pre-fill the common cases so the
          officer doesn't have to type from scratch. */}
      <Modal
        isOpen={showNotify}
        onClose={() => {
          if (!submittingNotify) setShowNotify(false);
        }}
        title={`Notify Customer - LN-${selected?.loanId}`}
      >
        <form onSubmit={handleNotify}>
          <div
            style={{
              background: '#eff6ff',
              border: '1px solid #93c5fd',
              padding: 10,
              borderRadius: 6,
              marginBottom: 14,
              fontSize: 13,
              color: '#1e3a8a',
            }}
          >
            Sends the message below to{' '}
            <strong>{selected?.customerName || 'the customer'}</strong>'s
            in-app inbox. A parallel <strong>EMAIL</strong> entry is recorded
            in the collection action log for this loan.
          </div>

          <div className="form-group">
            <label className="form-label">Quick templates</label>
            <div style={{ display: 'flex', flexWrap: 'wrap', gap: 6 }}>
              {NOTIFICATION_TEMPLATES.map((t) => (
                <button
                  key={t.label}
                  type="button"
                  className="btn btn-outline btn-sm"
                  onClick={() => setNotifyMessage(t.body)}
                >
                  {t.label}
                </button>
              ))}
            </div>
          </div>

          <div className="form-group">
            <label className="form-label">
              Message *{' '}
              <span style={{ fontWeight: 400, color: '#64748b', fontSize: 12 }}>
                ({notifyMessage.length}/500)
              </span>
            </label>
            <textarea
              className="form-control"
              rows="6"
              maxLength={500}
              value={notifyMessage}
              onChange={(e) => setNotifyMessage(e.target.value)}
              placeholder="Write your message to the customer..."
              required
            />
          </div>

          <div style={{ display: 'flex', gap: 8, justifyContent: 'flex-end' }}>
            <button
              type="button"
              className="btn btn-outline"
              disabled={submittingNotify}
              onClick={() => setShowNotify(false)}
            >
              Cancel
            </button>
            <button
              type="submit"
              className="btn btn-primary"
              disabled={submittingNotify || !notifyMessage.trim()}
              style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}
            >
              <Send size={16} strokeWidth={1.8} />
              {submittingNotify ? 'Sending...' : 'Send Notification'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
};

export default OverdueAccounts;
