import React, { useState } from 'react';
import { collectionsApi } from '../../api/collectionsApi';
import { toast } from 'react-toastify';

const BUCKET_META = {
  '0-30':  { color: '#f59e0b', bg: '#fffbeb', label: '0-30 Days',  severity: 'Early Delinquency' },
  '31-60': { color: '#f97316', bg: '#fff7ed', label: '31-60 Days', severity: 'Moderate Delinquency' },
  '61-90': { color: '#ef4444', bg: '#fef2f2', label: '61-90 Days', severity: 'High Delinquency' },
  '90+':   { color: '#7f1d1d', bg: '#fef2f2', label: '90+ Days',   severity: 'Non-Performing Asset (NPA)' },
};

const SyncStatus = () => {
  const [loanId, setLoanId] = useState('');
  const [result, setResult] = useState(null);
  const [loading, setLoading] = useState(false);

  const handleSync = async (e) => {
    e.preventDefault();
    if (!loanId) {
      toast.error('Loan ID is required');
      return;
    }
    setLoading(true);
    setResult(null);
    try {
      // Backend reads the loan's repayment schedule and computes DPD itself
      // from the oldest unpaid installment's due date. There is no manual
      // DPD override - this page only asks for the loan id.
      const data = await collectionsApi.updateBucket(loanId);
      setResult(data);
      toast.success('Delinquency status synced');
    } catch {
      // axios interceptor surfaces backend BusinessException messages
    } finally {
      setLoading(false);
    }
  };

  const bucketMeta = result ? BUCKET_META[result.currentBucket] : null;

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Sync Delinquency Status</h1>
          <p className="page-subtitle">
            Update a loan's delinquency bucket based on current Days Past Due (DPD).
            Buckets: 0-30 → ACTIVE, 31-60 → ACTIVE, 61-90 → ACTIVE, 90+ → NPA.
          </p>
        </div>
      </div>

      <div className="card" style={{ maxWidth: 480 }}>
        <h3 className="card-title">Recalculate Delinquency</h3>
        <form onSubmit={handleSync}>
          <div className="form-group">
            <label className="form-label">Loan Account ID *</label>
            <input
              type="number"
              className="form-control"
              placeholder="e.g. 1"
              value={loanId}
              onChange={(e) => setLoanId(e.target.value)}
              required
              min="1"
            />
            <small style={{ color: '#64748b' }}>
              DPD and bucket are computed server-side from the loan's repayment
              schedule. Bucket bands: 0-30, 31-60, 61-90 stay ACTIVE; 90+ flips
              to NPA.
            </small>
          </div>
          <button type="submit" className="btn btn-primary" disabled={loading}>
            {loading ? 'Syncing...' : 'Sync Status'}
          </button>
        </form>
      </div>

      {result && bucketMeta && (
        <div
          className="card"
          style={{
            maxWidth: 480,
            borderLeft: `4px solid ${bucketMeta.color}`,
            background: bucketMeta.bg,
          }}
        >
          <h3 className="card-title" style={{ color: bucketMeta.color }}>
            Sync Result
          </h3>
          <table style={{ width: '100%', borderCollapse: 'collapse' }}>
            <tbody>
              <tr>
                <td style={tdLabel}>Loan ID</td>
                <td style={tdValue}>{result.loanId}</td>
              </tr>
              <tr>
                <td style={tdLabel}>Days Past Due</td>
                <td style={tdValue}>{result.dpd} days</td>
              </tr>
              <tr>
                <td style={tdLabel}>Assigned Bucket</td>
                <td style={{ ...tdValue, fontWeight: 700, color: bucketMeta.color }}>
                  {bucketMeta.label}
                </td>
              </tr>
              <tr>
                <td style={tdLabel}>Severity</td>
                <td style={tdValue}>{bucketMeta.severity}</td>
              </tr>
              <tr>
                <td style={tdLabel}>Account Status</td>
                <td style={{ ...tdValue, fontWeight: 700 }}>{result.accountStatus}</td>
              </tr>
              <tr>
                <td style={tdLabel}>Message</td>
                <td style={tdValue}>{result.message}</td>
              </tr>
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
};

const tdLabel = { color: '#64748b', padding: '6px 0', width: '40%', fontSize: 14 };
const tdValue = { padding: '6px 0', fontSize: 14, fontWeight: 500 };

export default SyncStatus;
