import React, { useEffect, useState } from 'react';
import { Briefcase, AlertTriangle } from 'lucide-react';
import { loanAccountApi } from '../../api/loanAccountApi';
import { repaymentApi, scheduleApi } from '../../api/repaymentApi';
import { collectionsApi } from '../../api/collectionsApi';
import Loader from '../../components/common/Loader';
import Badge from '../../components/common/Badge';
import EmptyState from '../../components/common/EmptyState';
import Modal from '../../components/common/Modal';
import { formatCurrency, formatDate } from '../../utils/helpers';
import { toast } from 'react-toastify';

const OpsRepayments = () => {
  const [loans, setLoans] = useState([]);
  const [selected, setSelected] = useState(null);
  const [schedule, setSchedule] = useState([]);
  const [repayments, setRepayments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [showRepay, setShowRepay] = useState(false);
  const [formData, setFormData] = useState({
    amount: '',
    mode: 'CASH',
    component: 'PRINCIPAL',
  });

  const fetchLoans = async () => {
    try {
      // Backend LoanStatus enum is uppercase (ACTIVE/CLOSED/NPA). Passing
      // 'Active' returned nothing because Hibernate compares enum names
      // exactly. This is why the page was sometimes blank for ops users.
      const data = await loanAccountApi.getAll({ status: 'ACTIVE' });
      setLoans(data || []);
    } catch {
      // handled
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchLoans();
  }, []);

  // End-of-day sweep, two phases chained behind one click:
  //   1. Mark every DUE installment whose dueDate is past TODAY as OVERDUE
  //      (loan-servicing-service).
  //   2. Re-run delinquency sync for every active loan
  //      (delinquency-collection-npa-service): DPD is recomputed, the
  //      DelinquencyRecord is created / updated, anything past 90 DPD
  //      flips to NPA on both the delinquency record AND the LoanAccount
  //      itself, and every other ACTIVE loan held by the same customer
  //      is also flipped to NPA (cross-loan contagion).
  //
  // Without phase 2, marking installments overdue does nothing visible
  // on the Operations dashboard NPA tile or the Collections list - the
  // delinquency service only acts when somebody asks it to. Chaining
  // the two phases means Operations gets a single, atomic end-of-day
  // close button that matches what banks actually run.
  const handleMarkOverdue = async () => {
    if (!window.confirm(
      'End-of-day sweep:\n'
      + '  1. Mark every past-due DUE installment as OVERDUE.\n'
      + '  2. Recompute delinquency for every loan and flip NPAs '
        + '(plus the customer\'s other active loans, if any).\n\n'
      + 'Proceed?'
    )) {
      return;
    }
    try {
      await scheduleApi.markOverdue();
    } catch {
      // axios interceptor toasted the error; abort the sync step.
      return;
    }
    try {
      const summary = await collectionsApi.syncAll();
      // Backend returns { loansScanned, loansSkipped, delinquenciesUpdated,
      //                   newNpa, autoResolved, failures }.
      // Build a single concise toast that calls out the bits operations care
      // about: how many new NPAs landed (so they know to alert the recovery
      // team), how many auto-cleared, and whether anything failed.
      const parts = [];
      parts.push(`${summary?.delinquenciesUpdated ?? 0} delinquencies updated`);
      if (summary?.newNpa) parts.push(`${summary.newNpa} flipped to NPA`);
      if (summary?.autoResolved) parts.push(`${summary.autoResolved} auto-resolved`);
      if (summary?.failures) parts.push(`${summary.failures} failed - check logs`);
      toast.success(`Sweep complete. ${parts.join(' · ')}.`);
    } catch {
      // Phase 1 already succeeded; let the operator know.
      toast.warning('Installments marked overdue, but delinquency sync failed. '
        + 'Open Collections and trigger sync from there.');
    }
    // Reload details for the currently-selected loan, if any, so the
    // operator sees the new OVERDUE rows + DPD-driven status immediately.
    if (selected) {
      loadDetails(selected);
    }
  };

  const loadDetails = async (loan) => {
    setSelected(loan);
    try {
      const [s, r] = await Promise.all([
        repaymentApi.getSchedule(loan.loanAccountId),
        repaymentApi.getRepayments(loan.loanAccountId),
      ]);
      setSchedule(s || []);
      setRepayments(r || []);
    } catch {
      setSchedule([]);
      setRepayments([]);
    }
  };

  const handleRepay = async (e) => {
    e.preventDefault();
    try {
      await repaymentApi.recordRepayment(selected.loanAccountId, {
        amount: parseFloat(formData.amount),
        mode: formData.mode,
        component: formData.component,
        paidDate: new Date().toISOString(),
      });
      toast.success('Repayment recorded');
      setShowRepay(false);
      setFormData({ amount: '', mode: 'CASH', component: 'PRINCIPAL' });
      loadDetails(selected);
    } catch {
      // handled
    }
  };

  if (loading) return <Loader />;

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Repayments & Schedule</h1>
          <p className="page-subtitle">
            Record an EMI repayment against any active loan, or run the
            end-of-day sweep to flag installments that have crossed their
            due date.
          </p>
        </div>
        <button
          className="btn btn-outline"
          onClick={handleMarkOverdue}
          title="Flip every DUE installment whose due date has passed to OVERDUE"
          style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}
        >
          <AlertTriangle size={16} strokeWidth={1.8} />
          Mark Overdue (Sweep)
        </button>
      </div>

      <div className="card">
        <h3 className="card-title">Select Loan Account</h3>
        {loans.length === 0 ? (
          <EmptyState icon={<Briefcase size={28} strokeWidth={1.6} />} title="No active loans" />
        ) : (
          <div className="table-container">
            <table className="table">
              <thead>
                <tr>
                  <th>Loan No.</th>
                  <th>Customer</th>
                  <th>EMI</th>
                  <th>Outstanding</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                {loans.map((l) => (
                  <tr key={l.loanAccountId}>
                    <td><strong>{l.loanNumber}</strong></td>
                    <td>{l.customerName || '-'}</td>
                    <td>{formatCurrency(l.emiAmount)}</td>
                    <td>{formatCurrency(l.outstandingAmount || 0)}</td>
                    <td>
                      <button
                        className="btn btn-outline btn-sm"
                        onClick={() => loadDetails(l)}
                      >
                        View Details
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {selected && (
        <>
          <div className="card">
            <div className="flex-between mb-4">
              <h3 className="card-title">EMI Schedule - {selected.loanNumber}</h3>
              <div className="flex gap-2">
                <button
                  className="btn btn-primary btn-sm"
                  onClick={() => setShowRepay(true)}
                  disabled={schedule.length === 0}
                  title={
                    schedule.length === 0
                      ? 'No schedule yet - record a disbursement first to generate the EMI schedule'
                      : 'Record an EMI repayment against this schedule'
                  }
                >
                  Record Repayment
                </button>
              </div>
            </div>
            {schedule.length === 0 ? (
              <p className="text-muted">
                No EMI schedule for this loan yet. Schedules are generated
                automatically on the loan-servicing side the moment Operations
                records a disbursement. If you've just disbursed, give it a
                moment and refresh; if you still don't see one, the disbursement
                likely failed to fire the schedule-generation Feign call -
                check the loan-account-and-disburse-service logs.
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
                      <th>Total</th>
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

          {repayments.length > 0 && (
            <div className="card">
              <h3 className="card-title">Repayment History</h3>
              <div className="table-container">
                <table className="table">
                  <thead>
                    <tr>
                      <th>ID</th>
                      <th>Date</th>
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
            </div>
          )}
        </>
      )}

      <Modal
        isOpen={showRepay}
        onClose={() => setShowRepay(false)}
        title={`Record Repayment - ${selected?.loanNumber}`}
      >
        <form onSubmit={handleRepay}>
          <div className="form-row">
            <div className="form-group">
              <label className="form-label">Amount *</label>
              <input
                type="number"
                className="form-control"
                value={formData.amount}
                onChange={(e) => setFormData({ ...formData, amount: e.target.value })}
                required
              />
            </div>
            <div className="form-group">
              <label className="form-label">Component *</label>
              <select
                className="form-control"
                value={formData.component}
                onChange={(e) =>
                  setFormData({ ...formData, component: e.target.value })
                }
              >
                <option value="PRINCIPAL">Principal</option>
                <option value="INTEREST">Interest</option>
                <option value="CHARGES">Charges</option>
              </select>
            </div>
          </div>
          <div className="form-group">
            <label className="form-label">Mode *</label>
            <select
              className="form-control"
              value={formData.mode}
              onChange={(e) => setFormData({ ...formData, mode: e.target.value })}
            >
              <option value="CASH">Cash</option>
              <option value="NEFT">NEFT</option>
              <option value="UPI">UPI</option>
              <option value="CHEQUE">Cheque</option>
              <option value="RTGS">RTGS</option>
            </select>
          </div>
          <button type="submit" className="btn btn-success">Confirm Repayment</button>
        </form>
      </Modal>
    </div>
  );
};

export default OpsRepayments;
