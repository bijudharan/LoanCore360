import React, { useEffect, useState, useCallback } from 'react';
import { useNavigate, useLocation } from 'react-router-dom';
import { Briefcase, CheckCircle2, Send, AlertTriangle, RefreshCw } from 'lucide-react';
import { loanAccountApi } from '../../api/loanAccountApi';
import { reportsApi } from '../../api/reportsApi';
import StatCard from '../../components/common/StatCard';
import Loader from '../../components/common/Loader';
import Badge from '../../components/common/Badge';
import { formatCurrency, formatCurrencyCompact, formatDate } from '../../utils/helpers';

const OperationsDashboard = () => {
  const navigate = useNavigate();
  const location = useLocation();
  const [loans, setLoans] = useState([]);
  const [loading, setLoading] = useState(true);

  // Pulled out + useCallback so location.key + focus effects share one
  // reference. Previously this dashboard fetched only on mount, so the
  // NPA tile stayed stale after Operations ran the Mark-Overdue sweep -
  // even though every customer's loan had just flipped to NPA in the
  // backend, the tile kept saying 0 until a hard reload.
  const fetchLoans = useCallback(async () => {
    try {
      const [, l] = await Promise.all([
        reportsApi.getDashboardStats().catch(() => null),
        loanAccountApi.getAll(),
      ]);
      setLoans(l || []);
    } catch {
      // handled
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchLoans();
  }, [fetchLoans, location.key]);

  useEffect(() => {
    const onFocus = () => fetchLoans();
    window.addEventListener('focus', onFocus);
    return () => window.removeEventListener('focus', onFocus);
  }, [fetchLoans]);

  if (loading) return <Loader />;

  // Backend LoanStatus enum is ACTIVE / CLOSED / NPA (uppercase).
  // "Total Disbursed" here is approximated as sanctioned amount of ACTIVE loans -
  // until the disbursement table is queried, we don't have a real disbursed total.
  // Label says "Total Sanctioned" to reflect what we're actually showing.
  const activeLoans = loans.filter((l) => l.status === 'ACTIVE').length;
  const npaLoans = loans.filter((l) => l.status === 'NPA').length;
  const totalSanctioned = loans.reduce(
    (sum, l) => sum + (parseFloat(l.sanctionedAmount) || 0),
    0
  );

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Operations Dashboard</h1>
          <p className="page-subtitle">Loan accounts, disbursements & servicing</p>
        </div>
        <button
          type="button"
          className="btn btn-outline"
          onClick={fetchLoans}
          title="Re-fetch loan counts so the NPA tile reflects the latest sweep"
          style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}
        >
          <RefreshCw size={16} strokeWidth={1.8} />
          Refresh
        </button>
      </div>

      <div className="stats-grid">
        <StatCard label="Total Loan Accounts" value={loans.length} icon={<Briefcase size={22} strokeWidth={1.7} />} />
        <StatCard label="Active Loans" value={activeLoans} icon={<CheckCircle2 size={22} strokeWidth={1.7} />} type="success" />
        <StatCard
          label="Total Sanctioned"
          value={formatCurrencyCompact(totalSanctioned)}
          icon={<Send size={22} strokeWidth={1.7} />}
        />
        <StatCard label="NPA Accounts" value={npaLoans} icon={<AlertTriangle size={22} strokeWidth={1.7} />} type="danger" />
      </div>

      <div className="card">
        <div className="flex-between mb-4">
          <h3 className="card-title">Recent Loan Accounts</h3>
          <button
            className="btn btn-outline btn-sm"
            onClick={() => navigate('/operations/accounts')}
          >
            View All
          </button>
        </div>
        {loans.length === 0 ? (
          <p className="text-muted">No loan accounts</p>
        ) : (
          <div className="table-container">
            <table className="table">
              <thead>
                <tr>
                  <th>Loan No.</th>
                  <th>Customer</th>
                  <th>Amount</th>
                  <th>EMI</th>
                  <th>Start Date</th>
                  <th>Status</th>
                </tr>
              </thead>
              <tbody>
                {loans.slice(0, 8).map((l) => (
                  <tr key={l.loanAccountId}>
                    <td><strong>{l.loanNumber}</strong></td>
                    <td>{l.customerName || '-'}</td>
                    <td>{formatCurrency(l.sanctionedAmount)}</td>
                    <td>{formatCurrency(l.emiAmount)}</td>
                    <td>{formatDate(l.startDate)}</td>
                    <td><Badge status={l.status} /></td>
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

export default OperationsDashboard;
