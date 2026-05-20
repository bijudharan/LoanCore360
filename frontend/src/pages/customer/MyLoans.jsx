import React, { useEffect, useState, useCallback } from 'react';
import { useLocation } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import { applicationApi } from '../../api/applicationApi';
import { loanAccountApi } from '../../api/loanAccountApi';
import { scheduleApi } from '../../api/repaymentApi';
import Loader from '../../components/common/Loader';
import Badge from '../../components/common/Badge';
import EmptyState from '../../components/common/EmptyState';
import Modal from '../../components/common/Modal';
import CustomerSetup from '../../components/common/CustomerSetup';
import { formatCurrency, formatCurrencyCompact, formatDate } from '../../utils/helpers';
import { APPLICATION_STATUS } from '../../utils/constants';

const MyLoans = () => {
  const location = useLocation();
  const { customerId } = useAuth();
  const [loans, setLoans] = useState([]);
  const [loading, setLoading] = useState(true);
  const [selectedLoan, setSelectedLoan] = useState(null);
  const [schedule, setSchedule] = useState([]);
  // Track schedule fetch state separately so we can distinguish:
  //   "loading"  - still waiting on the API
  //   "ok"       - call returned successfully (schedule may or may not be empty)
  //   "forbidden" - 403 (permission misconfigured)
  //   "missing"  - 404 (backend confirms no schedule exists)
  //   "error"    - 5xx / network / anything else
  // Without this, every failure showed the same "not generated yet" message.
  const [scheduleState, setScheduleState] = useState('ok');

  const fetchLoans = useCallback(async () => {
    if (!customerId) {
      setLoading(false);
      return;
    }
    setLoading(true);
    try {
      // Two queries in parallel:
      //   1. Real loan accounts the bank has actually disbursed for me (have
      //      a loanAccountId, EMI, outstanding balance, etc).
      //   2. My approved applications - used to surface "Pending disbursement"
      //      rows for apps the approver has cleared but ops hasn't booked yet.
      // Anything covered by an existing loan-account row is dropped from the
      // pending list to avoid duplicates.
      const [accountsResp, appsResp] = await Promise.all([
        loanAccountApi.getByCustomer(customerId).catch(() => []),
        applicationApi.getByCustomer(customerId).catch(() => []),
      ]);
      const accounts = Array.isArray(accountsResp) ? accountsResp : (accountsResp?.content || []);
      const apps = Array.isArray(appsResp) ? appsResp : (appsResp?.content || []);

      const bookedAppIds = new Set(
        accounts.map((a) => a.applicationId).filter(Boolean)
      );

      const pending = apps
        .filter((a) => a.status === APPLICATION_STATUS.APPROVED)
        .filter((a) => !bookedAppIds.has(a.applicationId))
        .map((a) => ({
          loanAccountId: null,
          application: a,
          sanctionedAmount: a.requestedAmount,
          tenureMonths: a.tenureMonths,
          status: 'PENDING',
        }));

      setLoans([...accounts, ...pending]);
    } catch {
      setLoans([]);
    } finally {
      setLoading(false);
    }
  }, [customerId]);

  // Re-fetch on every visit AND on window focus, so an approval that
  // arrives while the customer is on a different tab is reflected here as
  // soon as they switch back - "Pending disbursement" rows appear without
  // needing a manual reload.
  useEffect(() => {
    fetchLoans();
  }, [fetchLoans, location.key]);

  useEffect(() => {
    const onFocus = () => fetchLoans();
    window.addEventListener('focus', onFocus);
    return () => window.removeEventListener('focus', onFocus);
  }, [fetchLoans]);

  const viewSchedule = async (loan) => {
    setSelectedLoan(loan);
    setSchedule([]);
    setScheduleState('loading');
    // No loanAccountId means this row is just an approved application that
    // hasn't been disbursed yet - there's no schedule to fetch. The modal
    // will explain that to the customer instead of showing "empty".
    if (!loan.loanAccountId) {
      setScheduleState('ok');
      return;
    }
    try {
      const data = await scheduleApi.getByLoan(loan.loanAccountId);
      setSchedule(Array.isArray(data) ? data : []);
      setScheduleState('ok');
    } catch (err) {
      const status = err?.response?.status;
      if (status === 403) {
        setScheduleState('forbidden');
      } else if (status === 404) {
        setScheduleState('missing');
      } else {
        setScheduleState('error');
      }
    }
  };

  // A row is a "real" loan only if backend gave us a loanAccountId. Otherwise
  // it's a customer-friendly placeholder for an approved application that's
  // waiting on the operations team to disburse.
  const isPlaceholder = (loan) => !loan.loanAccountId;

  if (!customerId) {
    return (
      <div>
        <div className="page-header"><h1 className="page-title">My Loans</h1></div>
        <CustomerSetup onComplete={fetchLoans} />
      </div>
    );
  }

  if (loading) return <Loader />;

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">My Loans</h1>
          <p className="page-subtitle">All your loan accounts</p>
        </div>
      </div>

      {loans.length === 0 ? (
        <EmptyState title="No loans yet" message="Once an application is approved and disbursed, the loan will appear here." />
      ) : (
        <div className="table-container">
          <table className="table">
            <thead>
              <tr>
                <th>Loan / App #</th>
                <th>Amount</th>
                <th>Tenure</th>
                <th>EMI</th>
                <th>Status</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {loans.map((loan, idx) => {
                const pending = isPlaceholder(loan);
                return (
                  <tr key={loan.loanAccountId || `app-${loan.application?.applicationId || idx}`}>
                    <td>
                      <strong>
                        {loan.loanNumber || `App #${loan.application?.applicationId}`}
                      </strong>
                      {pending && (
                        <div style={{ fontSize: 11, color: '#94a3b8', marginTop: 2 }}>
                          Pending disbursement
                        </div>
                      )}
                    </td>
                    <td>{formatCurrency(loan.sanctionedAmount || loan.application?.requestedAmount)}</td>
                    <td>{loan.tenureMonths || loan.application?.tenureMonths} months</td>
                    <td>{loan.emiAmount ? formatCurrency(loan.emiAmount) : '-'}</td>
                    <td><Badge status={pending ? 'PENDING' : loan.status} /></td>
                    <td>
                      <button
                        className="btn btn-outline btn-sm"
                        onClick={() => viewSchedule(loan)}
                        disabled={pending}
                        title={pending
                          ? 'Schedule appears once the operations team disburses the loan.'
                          : 'View EMI schedule'}
                      >
                        Schedule
                      </button>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}

      <Modal
        isOpen={!!selectedLoan}
        onClose={() => setSelectedLoan(null)}
        title={`EMI Schedule - ${selectedLoan?.loanNumber || 'Loan'}`}
        size="lg"
      >
        {scheduleState === 'loading' ? (
          <Loader />
        ) : scheduleState === 'forbidden' ? (
          <p className="text-muted">
            You don't have permission to view this schedule yet. This usually
            means the loan-servicing service needs a restart so the new
            customer-read permission is picked up. Try again in a minute.
          </p>
        ) : scheduleState === 'error' ? (
          <p className="text-muted">
            Couldn't load the schedule right now. Please try again, or contact
            your branch officer if the problem persists.
          </p>
        ) : schedule.length === 0 ? (
          <p className="text-muted">
            {selectedLoan && isPlaceholder(selectedLoan)
              ? 'This application has been approved but not yet disbursed by the operations team. The EMI schedule will appear here once the loan is booked.'
              : 'No EMI schedule exists for this loan yet. Schedules are generated automatically when Operations records a disbursement; if your loan was just disbursed, give it a moment and try again. If the issue persists, please contact your branch officer.'}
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
                  <tr key={s.scheduleId}>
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
      </Modal>
    </div>
  );
};

export default MyLoans;
