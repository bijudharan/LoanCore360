import React, { useEffect, useState, useMemo, useRef } from 'react';
import { Briefcase, Search, X, CheckCircle2 } from 'lucide-react';
import { loanAccountApi } from '../../api/loanAccountApi';
import { applicationApi } from '../../api/applicationApi';
import { productApi } from '../../api/productApi';
import { calculateEMI, formatCurrency, formatDate } from '../../utils/helpers';
import Loader from '../../components/common/Loader';
import Badge from '../../components/common/Badge';
import EmptyState from '../../components/common/EmptyState';
import Modal from '../../components/common/Modal';
import { toast } from 'react-toastify';

const LoanAccounts = () => {
  const [loans, setLoans] = useState([]);
  const [approvedApps, setApprovedApps] = useState([]);
  const [loading, setLoading] = useState(true);
  const [showCreate, setShowCreate] = useState(false);
  const [formData, setFormData] = useState({
    applicationId: '',
    sanctionedAmount: '',
    interestRate: '',
    tenureMonths: '',
    startDate: new Date().toISOString().split('T')[0],
  });

  // ── Typeahead state for the Approved Application picker ───────────────────
  // A native <select> over millions of approved apps is unusable. Ops needs to
  // type a customer name (or app #) and see only matching, unbooked apps.
  const [searchQuery, setSearchQuery] = useState('');
  const [isDropdownOpen, setIsDropdownOpen] = useState(false);
  const searchRef = useRef(null);

  const fetch = async () => {
    try {
      const [l, a] = await Promise.all([
        loanAccountApi.getAll().catch(() => []),
        // Backend expects /api/v1/applications/status/APPROVED, not ?status=Approved.
        applicationApi.getByStatus('APPROVED').catch(() => []),
      ]);
      setLoans(Array.isArray(l) ? l : (l?.content || []));
      setApprovedApps(Array.isArray(a) ? a : (a?.content || []));
    } catch {
      // handled by axios interceptor
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetch();
  }, []);

  // Applications that are APPROVED, NOT yet booked AND whose underlying
  // customer is not BLACKLISTED / CLOSED.
  //
  //   - Already-booked apps would 409 on submit (backend rejects).
  //   - BLACKLISTED customers (auto-set when one of their loans goes NPA)
  //     would 422 on submit (loan-account-and-disburse rejects). The
  //     picker hides them so ops never even sees the option - cleaner UX
  //     than letting them click through to an error toast.
  const unbookedApps = useMemo(() => {
    const bookedIds = new Set(
      loans.map((l) => l.applicationId).filter((id) => id != null)
    );
    return approvedApps.filter((a) => {
      if (bookedIds.has(a.applicationId)) return false;
      const cs = (a.customerStatus || 'ACTIVE').toUpperCase();
      if (cs === 'BLACKLISTED' || cs === 'CLOSED') return false;
      return true;
    });
  }, [approvedApps, loans]);

  // Stat for the "X available" / "Y hidden" hint under the picker.
  const hiddenBlacklisted = useMemo(() => {
    const bookedIds = new Set(
      loans.map((l) => l.applicationId).filter((id) => id != null)
    );
    return approvedApps.filter((a) => {
      if (bookedIds.has(a.applicationId)) return false;
      const cs = (a.customerStatus || 'ACTIVE').toUpperCase();
      return cs === 'BLACKLISTED' || cs === 'CLOSED';
    }).length;
  }, [approvedApps, loans]);

  // Case-insensitive substring match across customerName, application id,
  // and the requested amount as typed. Cap to 50 rows in the dropdown so a
  // huge unfiltered list never lags the modal.
  const filteredApps = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) return unbookedApps.slice(0, 50);
    return unbookedApps
      .filter((a) =>
        (a.customerName || '').toLowerCase().includes(q)
        || String(a.applicationId).includes(q)
        || String(a.requestedAmount ?? '').includes(q))
      .slice(0, 50);
  }, [unbookedApps, searchQuery]);

  // The application that's currently picked (drives the EMI preview etc.).
  const selectedApp = useMemo(() => {
    const id = parseInt(formData.applicationId);
    if (!Number.isFinite(id)) return null;
    return approvedApps.find((a) => a.applicationId === id) || null;
  }, [approvedApps, formData.applicationId]);

  const emi = calculateEMI(
    parseFloat(formData.sanctionedAmount),
    parseFloat(formData.interestRate),
    parseInt(formData.tenureMonths)
  );

  const selectApplication = async (app) => {
    setFormData((d) => ({
      ...d,
      applicationId: String(app.applicationId),
      sanctionedAmount: app.requestedAmount?.toString() || '',
      tenureMonths: app.tenureMonths?.toString() || '',
      // Clear the rate while we go fetch the product's active rule. We must
      // never submit without it - the backend would persist a null rate and
      // disbursement would NPE generating the schedule.
      interestRate: '',
    }));
    setSearchQuery(
      `#${app.applicationId} · ${app.customerName} · ${formatCurrency(app.requestedAmount)}`
    );
    setIsDropdownOpen(false);

    if (app.productId) {
      try {
        const rules = await productApi.getInterestRules(app.productId);
        const list = Array.isArray(rules) ? rules : (rules?.content || []);
        const active = list.find((r) => !r.effectiveTo) || list[0];
        if (active?.rate != null) {
          setFormData((d) => ({ ...d, interestRate: String(active.rate) }));
        } else {
          toast.error('This loan product has no active interest rule '
            + 'configured. Ask Admin to add an interest rule on the '
            + 'product before creating the loan account.');
        }
      } catch {
        toast.error('Could not fetch the product interest rule. Cannot '
          + 'create a loan account without a rate.');
      }
    }
  };

  const clearSelection = () => {
    setSearchQuery('');
    setFormData((d) => ({
      ...d,
      applicationId: '',
      sanctionedAmount: '',
      tenureMonths: '',
      interestRate: '',
    }));
    setIsDropdownOpen(false);
  };

  // Reset the modal whenever it closes so a fresh open starts blank.
  useEffect(() => {
    if (!showCreate) {
      setSearchQuery('');
      setIsDropdownOpen(false);
      setFormData((d) => ({
        ...d,
        applicationId: '',
        sanctionedAmount: '',
        tenureMonths: '',
        interestRate: '',
      }));
    }
  }, [showCreate]);

  // Close the typeahead dropdown when the user clicks outside the search
  // wrapper. mousedown (not click) fires before any blur side-effects, which
  // keeps the option-click flow working with onMouseDown.
  useEffect(() => {
    if (!isDropdownOpen) return undefined;
    const handler = (e) => {
      if (searchRef.current && !searchRef.current.contains(e.target)) {
        setIsDropdownOpen(false);
      }
    };
    document.addEventListener('mousedown', handler);
    return () => document.removeEventListener('mousedown', handler);
  }, [isDropdownOpen]);

  const handleCreate = async (e) => {
    e.preventDefault();
    // Hard guards: anything missing here means the backend would persist a
    // half-formed loan account and disbursement would later fail. Catch them
    // here with a clear message.
    if (!formData.applicationId) {
      toast.error('Pick an approved application first.');
      return;
    }
    const rate = parseFloat(formData.interestRate);
    const amount = parseFloat(formData.sanctionedAmount);
    const tenure = parseInt(formData.tenureMonths);
    if (!Number.isFinite(rate) || rate <= 0) {
      toast.error('Interest rate could not be fetched from the product. '
        + 'Check that the loan product has an active interest rule, then '
        + 're-select the application.');
      return;
    }
    if (!Number.isFinite(amount) || amount <= 0) {
      toast.error('Sanctioned amount is missing on the application.');
      return;
    }
    if (!Number.isFinite(tenure) || tenure <= 0) {
      toast.error('Tenure is missing on the application.');
      return;
    }
    try {
      await loanAccountApi.create({
        ...formData,
        applicationId: parseInt(formData.applicationId),
        sanctionedAmount: amount,
        interestRate: rate,
        tenureMonths: tenure,
        emiAmount: emi,
      });
      toast.success('Loan account created successfully');
      setShowCreate(false);
      fetch();
    } catch {
      // handled
    }
  };

  const handleClose = async (id) => {
    if (!window.confirm('Close this loan account?')) return;
    try {
      await loanAccountApi.close(id);
      toast.success('Loan account closed');
      fetch();
    } catch {
      // handled
    }
  };

  if (loading) return <Loader />;

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Loan Accounts</h1>
          <p className="page-subtitle">Create and manage loan accounts</p>
        </div>
        <button className="btn btn-primary" onClick={() => setShowCreate(true)}>
          + Create Loan Account
        </button>
      </div>

      {loans.length === 0 ? (
        <EmptyState icon={<Briefcase size={28} strokeWidth={1.6} />} title="No loan accounts yet" />
      ) : (
        <div className="table-container">
          <table className="table">
            <thead>
              <tr>
                <th>Loan No.</th>
                <th>Customer</th>
                <th>Sanctioned</th>
                <th>Rate</th>
                <th>EMI</th>
                <th>Tenure</th>
                <th>Start</th>
                <th>Status</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {loans.map((l) => (
                <tr key={l.loanAccountId}>
                  <td><strong>{l.loanNumber}</strong></td>
                  <td>{l.customerName || '-'}</td>
                  <td>{formatCurrency(l.sanctionedAmount)}</td>
                  <td>{l.interestRate}%</td>
                  <td>{formatCurrency(l.emiAmount)}</td>
                  <td>{l.tenureMonths}m</td>
                  <td>{formatDate(l.startDate)}</td>
                  <td><Badge status={l.status} /></td>
                  <td>
                    {l.status === 'ACTIVE' && (
                      <button
                        className="btn btn-danger btn-sm"
                        onClick={() => handleClose(l.loanAccountId)}
                      >
                        Close
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <Modal
        isOpen={showCreate}
        onClose={() => setShowCreate(false)}
        title="Create Loan Account"
      >
        <form onSubmit={handleCreate}>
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
            Loan terms (amount, rate, tenure) were finalized at approval and
            cannot be changed here. Your only decision is the{' '}
            <strong>start date</strong>; clicking Create Account books the
            loan with the approved terms.
          </div>

          {/* ── Typeahead picker ─────────────────────────────────────────── */}
          <div className="form-group" ref={searchRef} style={{ position: 'relative' }}>
            <label className="form-label">Approved Application *</label>
            <div style={{ position: 'relative' }}>
              <Search
                size={16}
                strokeWidth={1.8}
                style={{
                  position: 'absolute',
                  left: 12,
                  top: '50%',
                  transform: 'translateY(-50%)',
                  color: '#94a3b8',
                  pointerEvents: 'none',
                }}
              />
              <input
                type="text"
                className="form-control"
                placeholder={
                  unbookedApps.length === 0
                    ? 'No approved applications are waiting to be booked.'
                    : `Type customer name or application # (${unbookedApps.length} available)`
                }
                value={searchQuery}
                onChange={(e) => {
                  setSearchQuery(e.target.value);
                  setIsDropdownOpen(true);
                  // The user is editing freely; any previously-selected app
                  // is no longer valid until they pick again from the list.
                  if (formData.applicationId) {
                    setFormData((d) => ({
                      ...d,
                      applicationId: '',
                      sanctionedAmount: '',
                      tenureMonths: '',
                      interestRate: '',
                    }));
                  }
                }}
                onFocus={() => setIsDropdownOpen(true)}
                disabled={unbookedApps.length === 0}
                style={{
                  paddingLeft: 36,
                  paddingRight: formData.applicationId ? 36 : 12,
                  background: unbookedApps.length === 0 ? '#f3f4f6' : 'white',
                }}
                autoComplete="off"
              />
              {formData.applicationId && (
                <button
                  type="button"
                  onClick={clearSelection}
                  title="Clear selection"
                  style={{
                    position: 'absolute',
                    right: 6,
                    top: '50%',
                    transform: 'translateY(-50%)',
                    background: 'transparent',
                    border: 'none',
                    cursor: 'pointer',
                    padding: 4,
                    color: '#64748b',
                    display: 'inline-flex',
                    alignItems: 'center',
                  }}
                >
                  <X size={16} strokeWidth={2} />
                </button>
              )}
            </div>

            {isDropdownOpen && unbookedApps.length > 0 && (
              <div
                style={{
                  position: 'absolute',
                  top: '100%',
                  left: 0,
                  right: 0,
                  maxHeight: 280,
                  overflowY: 'auto',
                  background: 'white',
                  border: '1px solid #cbd5e1',
                  borderRadius: 6,
                  marginTop: 4,
                  boxShadow: '0 4px 12px rgba(15, 23, 42, 0.08)',
                  zIndex: 20,
                }}
              >
                {filteredApps.length === 0 ? (
                  <div style={{ padding: 12, color: '#94a3b8', fontSize: 13 }}>
                    No application matches "{searchQuery}".
                  </div>
                ) : (
                  filteredApps.map((app) => (
                    <div
                      key={app.applicationId}
                      // onMouseDown fires BEFORE input blur, so the click
                      // registers before the dropdown closes.
                      onMouseDown={(e) => {
                        e.preventDefault();
                        selectApplication(app);
                      }}
                      style={{
                        padding: '10px 12px',
                        cursor: 'pointer',
                        borderBottom: '1px solid #f1f5f9',
                        fontSize: 13,
                      }}
                      onMouseEnter={(e) => {
                        e.currentTarget.style.background = '#f1f5f9';
                      }}
                      onMouseLeave={(e) => {
                        e.currentTarget.style.background = 'transparent';
                      }}
                    >
                      <div>
                        <strong>#{app.applicationId}</strong>
                        {' · '}
                        <span>{app.customerName || 'Unknown customer'}</span>
                      </div>
                      <div style={{ color: '#64748b', fontSize: 12, marginTop: 2 }}>
                        {formatCurrency(app.requestedAmount)}
                        {' · '}
                        {app.tenureMonths} months
                        {app.productName ? ` · ${app.productName}` : ''}
                      </div>
                    </div>
                  ))
                )}
                {unbookedApps.length > filteredApps.length && (
                  <div
                    style={{
                      padding: '8px 12px',
                      color: '#94a3b8',
                      fontSize: 11,
                      borderTop: '1px solid #f1f5f9',
                      background: '#fafafa',
                    }}
                  >
                    Showing {filteredApps.length} of {unbookedApps.length} matches.
                    Refine your search to narrow further.
                  </div>
                )}
              </div>
            )}

            <small className="text-muted" style={{ fontSize: 12, display: 'block', marginTop: 4 }}>
              {unbookedApps.length === 0 ? (
                <>
                  No approved applications are eligible to be booked right now.
                  Either every one has already been booked, or the remaining
                  customers are BLACKLISTED / CLOSED.
                </>
              ) : (
                <>
                  Only approved applications whose customer is not blacklisted
                  and that haven&apos;t been booked yet are shown.{' '}
                  <strong>{unbookedApps.length}</strong> available
                  {hiddenBlacklisted > 0 && (
                    <>
                      {' '}· {hiddenBlacklisted} hidden (customer BLACKLISTED
                      from an NPA exposure)
                    </>
                  )}
                  .
                </>
              )}
            </small>

            {selectedApp && (
              <div
                style={{
                  background: '#f0fdf4',
                  border: '1px solid #86efac',
                  padding: 10,
                  borderRadius: 6,
                  marginTop: 8,
                  fontSize: 13,
                  color: '#166534',
                  display: 'flex',
                  alignItems: 'center',
                  gap: 8,
                }}
              >
                <CheckCircle2 size={16} strokeWidth={2} />
                Selected: <strong>{selectedApp.customerName}</strong>
                {' · '}
                {formatCurrency(selectedApp.requestedAmount)}
                {' · '}
                {selectedApp.tenureMonths} months
              </div>
            )}
          </div>

          <div className="form-row">
            <div className="form-group">
              <label className="form-label">Sanctioned Amount</label>
              <input
                type="number"
                className="form-control"
                value={formData.sanctionedAmount}
                readOnly
                disabled
                title="Sanctioned at approval - inherited from the application"
                style={{ background: '#f3f4f6', cursor: 'not-allowed' }}
              />
              <small className="text-muted" style={{ fontSize: 12 }}>
                Inherited from approved application
              </small>
            </div>
            <div className="form-group">
              <label className="form-label">Interest Rate (%)</label>
              <input
                type="number"
                step="0.01"
                className="form-control"
                value={formData.interestRate}
                readOnly
                disabled
                title="Rate is determined by the product's active interest rule"
                style={{ background: '#f3f4f6', cursor: 'not-allowed' }}
              />
              <small className="text-muted" style={{ fontSize: 12 }}>
                Set automatically from the loan product's active rate
              </small>
            </div>
          </div>
          <div className="form-row">
            <div className="form-group">
              <label className="form-label">Tenure (Months)</label>
              <input
                type="number"
                className="form-control"
                value={formData.tenureMonths}
                readOnly
                disabled
                title="Tenure was agreed at approval"
                style={{ background: '#f3f4f6', cursor: 'not-allowed' }}
              />
              <small className="text-muted" style={{ fontSize: 12 }}>
                Inherited from approved application
              </small>
            </div>
            <div className="form-group">
              <label className="form-label">Start Date *</label>
              <input
                type="date"
                className="form-control"
                value={formData.startDate}
                onChange={(e) =>
                  setFormData({ ...formData, startDate: e.target.value })
                }
                required
              />
            </div>
          </div>
          {emi > 0 && (
            <div style={{ background: '#eff6ff', padding: 12, borderRadius: 8, marginBottom: 16 }}>
              <strong>Computed EMI: {formatCurrency(emi)} / month</strong>
            </div>
          )}
          <button
            type="submit"
            className="btn btn-primary"
            disabled={!formData.applicationId}
          >
            Create Account
          </button>
        </form>
      </Modal>
    </div>
  );
};

export default LoanAccounts;
