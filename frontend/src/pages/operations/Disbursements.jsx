import React, { useEffect, useState } from 'react';
import { loanAccountApi } from '../../api/loanAccountApi';
import Loader from '../../components/common/Loader';
import Badge from '../../components/common/Badge';
import EmptyState from '../../components/common/EmptyState';
import Modal from '../../components/common/Modal';
import { formatCurrency, formatDate } from '../../utils/helpers';
import { toast } from 'react-toastify';

const Disbursements = () => {
  const [loans, setLoans] = useState([]);
  const [recent, setRecent] = useState([]);          // bank-wide history
  // Real per-loan disbursed totals, computed from POSTED disbursement records.
  // Replaces the old "ACTIVE means fully disbursed" heuristic that left the
  // Disburse button permanently disabled on every active loan.
  const [disbursedByLoan, setDisbursedByLoan] = useState({});
  const [selectedLoan, setSelectedLoan] = useState(null);
  const [disbursements, setDisbursements] = useState([]); // selected loan's history
  const [loading, setLoading] = useState(true);
  const [showModal, setShowModal] = useState(false);
  const [formData, setFormData] = useState({ amount: '', mode: 'NEFT' });

  const fetch = async () => {
    try {
      const [accountsData, recentData] = await Promise.all([
        loanAccountApi.getAll().catch(() => []),
        loanAccountApi.getDisbursements().catch(() => []),
      ]);
      const accounts = Array.isArray(accountsData) ? accountsData : (accountsData?.content || []);
      const history  = Array.isArray(recentData)   ? recentData   : (recentData?.content   || []);

      // Sum POSTED disbursement amounts per loan account. Only POSTED counts
      // toward the running total - INITIATED is in-flight, CLOSED was rolled
      // back. Backend blocks a second POSTED disbursement while one exists,
      // so this map effectively answers "has any money gone out yet for this
      // loan, and how much?".
      const byLoan = {};
      for (const d of history) {
        if (d.status === 'POSTED' && d.loanAccountId != null) {
          byLoan[d.loanAccountId] = (byLoan[d.loanAccountId] || 0) + Number(d.amount || 0);
        }
      }

      setLoans(accounts.filter((l) => l.status === 'ACTIVE'));
      setDisbursedByLoan(byLoan);
      setRecent(history);
    } catch {
      // handled by axios interceptor
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetch();
  }, []);

  const viewDisbursements = async (loan) => {
    setSelectedLoan(loan);
    try {
      const data = await loanAccountApi.getDisbursementsByLoan(loan.loanAccountId);
      setDisbursements(Array.isArray(data) ? data : (data?.content || []));
    } catch {
      setDisbursements([]);
    }
  };

  const openDisburse = (loan) => {
    setSelectedLoan(loan);
    // Pre-fill with the sanctioned amount as a convenience; the operations
    // officer can edit it down before confirming. The input's max attribute
    // and the backend's hasActiveDisbursement check both prevent over-disbursing.
    setFormData({ amount: loan.sanctionedAmount?.toString() || '', mode: 'NEFT' });
    setShowModal(true);
  };

  const handleDisburse = async (e) => {
    e.preventDefault();
    try {
      await loanAccountApi.disburse(selectedLoan.loanAccountId, {
        amount: parseFloat(formData.amount),
        mode: formData.mode,
        disbursementDate: new Date().toISOString(),
      });
      toast.success('Disbursement initiated');
      setShowModal(false);
      fetch();
    } catch {
      // handled
    }
  };

  if (loading) return <Loader />;

  return (
    <div>
      <div className="page-header">
        <h1 className="page-title">Disbursements</h1>
      </div>

      {loans.length === 0 ? (
        <EmptyState title="No active loans" />
      ) : (
        <div className="card">
          <h3 className="card-title">Active Loan Accounts</h3>
          <div className="table-container">
            <table className="table">
              <thead>
                <tr>
                  <th>Loan No.</th>
                  <th>Customer</th>
                  <th>Sanctioned</th>
                  <th>Disbursed</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {loans.map((l) => {
                  const sanctioned = Number(l.sanctionedAmount || 0);
                  const disbursed = disbursedByLoan[l.loanAccountId] || 0;
                  // outstandingAmount is a @Transient field populated by
                  // loan-account-and-disburse-service from loan-servicing-service
                  // (sum of DUE + OVERDUE installments). When > 0 we know the
                  // customer hasn't fully repaid the prior tranche.
                  const outstanding = Number(l.outstandingAmount || 0);
                  const fullyDisbursed = disbursed >= sanctioned && sanctioned > 0;
                  // Sequential-tranche rule: once money has gone out, no more
                  // disbursement is allowed until every EMI of the prior tranche
                  // is PAID. Backend enforces the same gate — this is just so the
                  // operations officer sees the button disabled instead of clicking
                  // and getting a 400.
                  const repaymentPending = disbursed > 0 && outstanding > 0;
                  const disableDisburse = fullyDisbursed || repaymentPending;
                  const disburseTitle = fullyDisbursed
                    ? 'Already fully disbursed'
                    : repaymentPending
                    ? `Previous tranche still being repaid (${formatCurrency(outstanding)} outstanding). Customer must complete EMIs before next disbursement.`
                    : 'Disburse this loan';
                  return (
                    <tr key={l.loanAccountId}>
                      <td><strong>{l.loanNumber}</strong></td>
                      <td>{l.customerName || '-'}</td>
                      <td>{formatCurrency(sanctioned)}</td>
                      <td>{formatCurrency(disbursed)}</td>
                      <td><Badge status={l.status} /></td>
                      <td>
                        <button
                          className="btn btn-primary btn-sm"
                          onClick={() => openDisburse(l)}
                          disabled={disableDisburse}
                          title={disburseTitle}
                        >
                          Disburse
                        </button>{' '}
                        <button
                          className="btn btn-outline btn-sm"
                          onClick={() => viewDisbursements(l)}
                        >
                          History
                        </button>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {selectedLoan && disbursements.length > 0 && (
        <div className="card">
          <h3 className="card-title">
            Disbursement History - {selectedLoan.loanNumber}
          </h3>
          <div className="table-container">
            <table className="table">
              <thead>
                <tr>
                  <th>ID</th>
                  <th>Amount</th>
                  <th>Date</th>
                  <th>Mode</th>
                  <th>Status</th>
                </tr>
              </thead>
              <tbody>
                {disbursements.map((d) => (
                  <tr key={d.disbursementId}>
                    <td>#{d.disbursementId}</td>
                    <td>{formatCurrency(d.amount)}</td>
                    <td>{formatDate(d.disbursementDate)}</td>
                    <td>{d.mode}</td>
                    <td><Badge status={d.status} /></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {recent.length > 0 && (
        <div className="card">
          <h3 className="card-title">Recent Disbursements (bank-wide)</h3>
          <div className="table-container">
            <table className="table">
              <thead>
                <tr>
                  <th>Disbursement #</th>
                  <th>Loan A/c</th>
                  <th>Amount</th>
                  <th>Date</th>
                  <th>Mode</th>
                  <th>Status</th>
                </tr>
              </thead>
              <tbody>
                {recent.slice(0, 20).map((d) => (
                  <tr key={d.disbursementId}>
                    <td>#{d.disbursementId}</td>
                    <td>{d.loanAccountId ? `#${d.loanAccountId}` : '-'}</td>
                    <td>{formatCurrency(d.amount)}</td>
                    <td>{formatDate(d.disbursementDate)}</td>
                    <td>{d.mode}</td>
                    <td><Badge status={d.status} /></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      <Modal
        isOpen={showModal}
        onClose={() => setShowModal(false)}
        title={`Disburse - ${selectedLoan?.loanNumber}`}
      >
        {selectedLoan && (
          <p className="text-muted" style={{ fontSize: 13, marginTop: 0 }}>
            Sanctioned amount for this loan:{' '}
            <strong>{formatCurrency(selectedLoan.sanctionedAmount)}</strong>.
            Enter the amount you want to disburse now - the EMI schedule will
            be generated automatically on the loan-servicing side once this
            posts.
          </p>
        )}
        <form onSubmit={handleDisburse}>
          <div className="form-group">
            <label className="form-label">Amount (₹) *</label>
            <input
              type="number"
              className="form-control"
              value={formData.amount}
              onChange={(e) => setFormData({ ...formData, amount: e.target.value })}
              required
              min="1"
              max={selectedLoan?.sanctionedAmount || undefined}
              step="0.01"
            />
          </div>
          <div className="form-group">
            <label className="form-label">Mode *</label>
            <select
              className="form-control"
              value={formData.mode}
              onChange={(e) => setFormData({ ...formData, mode: e.target.value })}
            >
              <option value="NEFT">NEFT</option>
              <option value="RTGS">RTGS</option>
              <option value="Transfer">Transfer</option>
            </select>
          </div>
          <button type="submit" className="btn btn-success">Confirm Disbursement</button>
        </form>
      </Modal>
    </div>
  );
};

export default Disbursements;
