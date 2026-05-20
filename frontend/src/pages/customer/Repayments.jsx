import React, { useEffect, useState } from 'react';
import { useAuth } from '../../context/AuthContext';
import { loanAccountApi } from '../../api/loanAccountApi';
import { repaymentApi } from '../../api/repaymentApi';
import Loader from '../../components/common/Loader';
import Badge from '../../components/common/Badge';
import EmptyState from '../../components/common/EmptyState';
import { formatCurrency, formatDate } from '../../utils/helpers';

// Customer-facing Repayments page. Read-only by design: customers do not
// self-record repayments in real banking - payments arrive via UPI, NEFT,
// branch counter, etc., and Operations posts them to the ledger. This page
// answers the questions a customer actually asks:
//   1. What EMIs are coming up and when are they due?
//   2. Which EMIs have I already paid?
//   3. What did the bank record for each payment?
const Repayments = () => {
  const { customerId } = useAuth();
  const [loans, setLoans] = useState([]);
  const [selectedLoanId, setSelectedLoanId] = useState('');
  const [schedule, setSchedule] = useState([]);
  const [repayments, setRepayments] = useState([]);
  const [loadingLoans, setLoadingLoans] = useState(true);
  const [loadingDetails, setLoadingDetails] = useState(false);

  // Load the customer's loans on mount. Filter to ACTIVE loans only - a
  // CLOSED loan has no upcoming repayments and shouldn't clutter the dropdown.
  useEffect(() => {
    const load = async () => {
      if (!customerId) {
        setLoadingLoans(false);
        return;
      }
      try {
        const data = await loanAccountApi.getByCustomer(customerId);
        const list = Array.isArray(data) ? data : (data?.content || []);
        const active = list.filter((l) => l.status === 'ACTIVE');
        setLoans(active);
        // Auto-select the first active loan so the page isn't blank on first
        // open. The customer can switch loans via the dropdown.
        if (active.length > 0) {
          setSelectedLoanId(String(active[0].loanAccountId));
        }
      } catch {
        setLoans([]);
      } finally {
        setLoadingLoans(false);
      }
    };
    load();
  }, [customerId]);

  // When the customer picks a loan, fetch both its EMI schedule and its
  // payment history in parallel. Both endpoints now allow CUSTOMER read access
  // (see loan-servicing-service SecurityConfig).
  useEffect(() => {
    if (!selectedLoanId) {
      setSchedule([]);
      setRepayments([]);
      return;
    }
    const load = async () => {
      setLoadingDetails(true);
      try {
        const [s, r] = await Promise.all([
          repaymentApi.getSchedule(selectedLoanId).catch(() => []),
          repaymentApi.getRepayments(selectedLoanId).catch(() => []),
        ]);
        setSchedule(Array.isArray(s) ? s : []);
        setRepayments(Array.isArray(r) ? r : []);
      } finally {
        setLoadingDetails(false);
      }
    };
    load();
  }, [selectedLoanId]);

  if (loadingLoans) return <Loader />;

  const selectedLoan = loans.find(
    (l) => String(l.loanAccountId) === String(selectedLoanId)
  );

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Repayments</h1>
          <p className="page-subtitle">
            View your EMI schedule and the payments your bank has recorded.
            Make your EMI payment through your usual banking channel (UPI,
            NEFT, branch, etc.) - once the bank receives it, the Operations
            team posts it here and it will appear in your history below.
          </p>
        </div>
      </div>

      {loans.length === 0 ? (
        <EmptyState
          title="No active loans"
          message="You don't have an active loan yet. Once a branch officer submits your application and the bank disburses it, your EMI schedule will appear here."
        />
      ) : (
        <>
          <div className="card">
            <div className="form-group" style={{ maxWidth: 480 }}>
              <label className="form-label">Select Loan</label>
              <select
                className="form-control"
                value={selectedLoanId}
                onChange={(e) => setSelectedLoanId(e.target.value)}
              >
                {loans.map((l) => (
                  <option key={l.loanAccountId} value={l.loanAccountId}>
                    {l.loanNumber} · {formatCurrency(l.sanctionedAmount)} ·
                    EMI {formatCurrency(l.emiAmount)}
                  </option>
                ))}
              </select>
            </div>
          </div>

          {selectedLoan && (
            <div className="card">
              <div className="flex-between mb-4">
                <h3 className="card-title">
                  EMI Schedule - {selectedLoan.loanNumber}
                </h3>
                <span className="text-muted" style={{ fontSize: 13 }}>
                  Outstanding: <strong>{formatCurrency(selectedLoan.outstandingAmount || 0)}</strong>
                </span>
              </div>
              {loadingDetails ? (
                <Loader />
              ) : schedule.length === 0 ? (
                <p className="text-muted">
                  No schedule yet. The bank generates your EMI schedule
                  automatically when the loan is disbursed. If your loan was
                  just disbursed, refresh in a moment.
                </p>
              ) : (
                <div className="table-container">
                  <table className="table">
                    <thead>
                      <tr>
                        <th>#</th>
                        <th>Due Date</th>
                        <th>Principal</th>
                        <th>Interest</th>
                        <th>Total Due</th>
                        <th>Status</th>
                      </tr>
                    </thead>
                    <tbody>
                      {schedule.map((s) => (
                        <tr key={s.scheduleId || s.installmentNo}>
                          <td>{s.installmentNo}</td>
                          <td>{formatDate(s.dueDate)}</td>
                          <td>{formatCurrency(s.principalDue)}</td>
                          <td>{formatCurrency(s.interestDue)}</td>
                          <td><strong>{formatCurrency(s.totalDue)}</strong></td>
                          <td><Badge status={s.status} /></td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          )}

          {selectedLoan && (
            <div className="card">
              <h3 className="card-title">Payment History</h3>
              {loadingDetails ? (
                <Loader />
              ) : repayments.length === 0 ? (
                <p className="text-muted">
                  No payments recorded yet. Once you make an EMI payment and the
                  bank posts it, it will appear here.
                </p>
              ) : (
                <div className="table-container">
                  <table className="table">
                    <thead>
                      <tr>
                        <th>Payment ID</th>
                        <th>Paid Date</th>
                        <th>Amount</th>
                        <th>Component</th>
                        <th>Mode</th>
                        <th>Status</th>
                      </tr>
                    </thead>
                    <tbody>
                      {repayments.map((r) => (
                        <tr key={r.repaymentId}>
                          <td>#{r.repaymentId}</td>
                          <td>{formatDate(r.paidDate)}</td>
                          <td>{formatCurrency(r.amount)}</td>
                          <td>{r.component}</td>
                          <td>{r.mode}</td>
                          <td><Badge status={r.status} /></td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          )}
        </>
      )}
    </div>
  );
};

export default Repayments;
