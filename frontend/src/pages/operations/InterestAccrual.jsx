import React, { useEffect, useState } from 'react';
import { TrendingUp } from 'lucide-react';
import { loanAccountApi } from '../../api/loanAccountApi';
import { repaymentApi } from '../../api/repaymentApi';
import Loader from '../../components/common/Loader';
import EmptyState from '../../components/common/EmptyState';
import { formatCurrency, formatDate } from '../../utils/helpers';
import { toast } from 'react-toastify';

const InterestAccrual = () => {
  const [loans, setLoans] = useState([]);
  const [selectedId, setSelectedId] = useState('');
  const [accruals, setAccruals] = useState([]);
  const [loading, setLoading] = useState(true);
  const [posting, setPosting] = useState(false);

  useEffect(() => {
    const fetch = async () => {
      try {
        // Backend doesn't filter by status; we ask for everything and filter here.
        // Status from backend is UPPERCASE (ACTIVE/CLOSED/NPA).
        const data = await loanAccountApi.getAll();
        const list = Array.isArray(data) ? data : (data?.content || []);
        setLoans(list.filter((l) => l.status === 'ACTIVE'));
      } catch {
        // handled
      } finally {
        setLoading(false);
      }
    };
    fetch();
  }, []);

  useEffect(() => {
    if (!selectedId) return;
    const fetch = async () => {
      try {
        const data = await repaymentApi.getAccruals(selectedId);
        setAccruals(data || []);
      } catch {
        setAccruals([]);
      }
    };
    fetch();
  }, [selectedId]);

  // Format a Date as yyyy-MM-dd (the format Spring/Jackson expects for LocalDate).
  const fmtDate = (d) => d.toISOString().slice(0, 10);

  const postAccrual = async () => {
    setPosting(true);
    try {
      const today = new Date();
      const periodStart = fmtDate(new Date(today.getFullYear(), today.getMonth(), 1));
      const periodEnd = fmtDate(today);
      const postedDate = fmtDate(today);

      // Backend requires interestAmount > 0. Until the backend computes it itself,
      // we approximate it client-side using the loan's sanctioned amount and rate:
      //   period interest = sanctioned × (rate/100) × (days in period / 365)
      // This is a simple straight-line approximation - fine for the demo flow.
      // In a real bank, interest is computed by the loan-servicing service based
      // on actual outstanding principal, not sanctioned amount.
      const loan = loans.find((l) => String(l.loanAccountId) === String(selectedId));
      const sanctioned = parseFloat(loan?.sanctionedAmount || 0);
      const rate = parseFloat(loan?.interestRate || 0);
      const days =
        Math.round(
          (new Date(periodEnd) - new Date(periodStart)) / (24 * 60 * 60 * 1000)
        ) + 1; // inclusive of both endpoints
      const interestAmount = Math.max(
        0.01,
        +((sanctioned * (rate / 100) * days) / 365).toFixed(2)
      );

      await repaymentApi.postAccrual(selectedId, {
        periodStart,
        periodEnd,
        postedDate,
        interestAmount,
      });
      toast.success('Interest accrual posted');
      const data = await repaymentApi.getAccruals(selectedId);
      setAccruals(Array.isArray(data) ? data : (data?.content || []));
    } catch {
      // handled
    } finally {
      setPosting(false);
    }
  };

  if (loading) return <Loader />;

  return (
    <div>
      <div className="page-header">
        <h1 className="page-title">Interest Accrual</h1>
      </div>

      <div className="card">
        <div className="form-row">
          <div className="form-group">
            <label className="form-label">Select Loan Account</label>
            <select
              className="form-control"
              value={selectedId}
              onChange={(e) => setSelectedId(e.target.value)}
            >
              <option value="">Select loan</option>
              {loans.map((l) => (
                <option key={l.loanAccountId} value={l.loanAccountId}>
                  {l.loanNumber} - {l.customerName}
                </option>
              ))}
            </select>
          </div>
          {selectedId && (
            <div className="form-group" style={{ display: 'flex', alignItems: 'flex-end' }}>
              <button className="btn btn-primary" onClick={postAccrual} disabled={posting}>
                {posting ? 'Posting...' : 'Post Current Period Accrual'}
              </button>
            </div>
          )}
        </div>
      </div>

      {selectedId && (
        <div className="card">
          <h3 className="card-title">Accrual History</h3>
          {accruals.length === 0 ? (
            <EmptyState icon={<TrendingUp size={28} strokeWidth={1.6} />} title="No accruals posted" />
          ) : (
            <div className="table-container">
              <table className="table">
                <thead>
                  <tr>
                    <th>ID</th>
                    <th>Period Start</th>
                    <th>Period End</th>
                    <th>Interest Amount</th>
                    <th>Posted Date</th>
                  </tr>
                </thead>
                <tbody>
                  {accruals.map((a) => (
                    <tr key={a.accrualId}>
                      <td>#{a.accrualId}</td>
                      <td>{formatDate(a.periodStart)}</td>
                      <td>{formatDate(a.periodEnd)}</td>
                      <td><strong>{formatCurrency(a.interestAmount)}</strong></td>
                      <td>{formatDate(a.postedDate)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}
    </div>
  );
};

export default InterestAccrual;
