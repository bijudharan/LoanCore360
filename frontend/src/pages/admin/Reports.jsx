import React, { useState, useEffect } from 'react';
import { BarChart3 } from 'lucide-react';
import { analyticsApi, reportsApi } from '../../api/analyticsApi';
import Loader from '../../components/common/Loader';
import EmptyState from '../../components/common/EmptyState';
import { formatCurrency, formatDateTime, todayIso } from '../../utils/helpers';
import { toast } from 'react-toastify';

const REPORT_TYPES = [
  { value: 'PORTFOLIO', label: 'Portfolio Summary' },
  { value: 'PAR', label: 'Portfolio at Risk' },
  { value: 'NPA', label: 'NPA Report' },
  { value: 'DISBURSEMENT', label: 'Disbursement Report' },
  { value: 'OVERDUE', label: 'Overdue Report' },
  { value: 'COLLECTION_EFFICIENCY', label: 'Collection Efficiency' },
];

const SCOPES = ['BRANCH', 'PRODUCT', 'PERIOD', 'OVERALL'];

// Field-label maps matching the backend DTOs in
// loancore360-analytics/dto/response/*.java. Order = display order.
const FIELD_LABELS = {
  PORTFOLIO: [
    ['totalActiveLoans', 'Total Active Loans', 'count'],
    ['totalClosedLoans', 'Total Closed Loans', 'count'],
    ['totalNpaLoans', 'Total NPA Loans', 'count'],
    ['totalSanctionedAmount', 'Total Sanctioned', 'currency'],
    ['totalDisbursedAmount', 'Total Disbursed', 'currency'],
    ['totalOutstandingPrincipal', 'Outstanding Principal', 'currency'],
    ['averageLoanSize', 'Average Loan Size', 'currency'],
    ['asOfDate', 'As Of', 'date'],
  ],
  PAR: [
    ['totalPortfolioOutstanding', 'Portfolio Outstanding', 'currency'],
    ['par30Amount', 'PAR 30 Amount', 'currency'],
    ['par30Ratio', 'PAR 30 Ratio (%)', 'percent'],
    ['par60Amount', 'PAR 60 Amount', 'currency'],
    ['par60Ratio', 'PAR 60 Ratio (%)', 'percent'],
    ['par90Amount', 'PAR 90 Amount', 'currency'],
    ['par90Ratio', 'PAR 90 Ratio (%)', 'percent'],
    ['asOfDate', 'As Of', 'date'],
  ],
  NPA: [
    ['totalNpaAccounts', 'NPA Accounts', 'count'],
    ['totalNpaOutstanding', 'NPA Outstanding', 'currency'],
    ['totalPortfolioOutstanding', 'Portfolio Outstanding', 'currency'],
    ['npaRatio', 'NPA Ratio (%)', 'percent'],
    ['asOfDate', 'As Of', 'date'],
  ],
  DISBURSEMENT: [
    ['totalDisbursements', 'Total Disbursements', 'count'],
    ['totalDisbursedAmount', 'Total Disbursed Amount', 'currency'],
    ['averageDisbursementAmount', 'Average Disbursement', 'currency'],
    ['fromDate', 'From Date', 'date'],
    ['toDate', 'To Date', 'date'],
  ],
  OVERDUE: [
    ['totalOverdueAccounts', 'Total Overdue Accounts', 'count'],
    ['totalOverdueAmount', 'Total Overdue Amount', 'currency'],
    ['asOfDate', 'As Of', 'date'],
  ],
  COLLECTION_EFFICIENCY: [
    ['totalEmiDemand', 'EMI Demand', 'currency'],
    ['totalCollected', 'Total Collected', 'currency'],
    ['collectionEfficiency', 'Collection Efficiency (%)', 'percent'],
    ['fromDate', 'From Date', 'date'],
    ['toDate', 'To Date', 'date'],
  ],
};

const formatValue = (val, type) => {
  if (val == null) return '-';
  if (type === 'currency') return formatCurrency(Number(val) || 0);
  if (type === 'percent') return `${Number(val).toFixed(2)}%`;
  if (type === 'date') return val;
  if (type === 'count') return Number(val).toLocaleString();
  if (typeof val === 'object') return JSON.stringify(val);
  return String(val);
};

const Reports = () => {
  const [reportType, setReportType] = useState('PORTFOLIO');
  const [scope, setScope] = useState('OVERALL');
  const [from, setFrom] = useState('');
  const [to, setTo] = useState(todayIso());
  const [data, setData] = useState(null);
  const [savedReport, setSavedReport] = useState(null);
  const [loading, setLoading] = useState(false);
  const [history, setHistory] = useState([]);
  const [viewingSavedId, setViewingSavedId] = useState(null);
  // Filter the SAVED reports list (not the report being generated). Both
  // empty = list everything; otherwise we hit the type-specific or
  // scope-specific endpoint. If both filters are set we ask by type and
  // then narrow client-side by scope, since the backend only exposes one
  // filter at a time.
  const [filterType, setFilterType] = useState('');
  const [filterScope, setFilterScope] = useState('');

  const loadHistory = async () => {
    try {
      let raw;
      if (filterType && !filterScope) {
        raw = await reportsApi.getByType(filterType);
      } else if (filterScope && !filterType) {
        raw = await reportsApi.getByScope(filterScope);
      } else if (filterType && filterScope) {
        raw = await reportsApi.getByType(filterType);
      } else {
        raw = await reportsApi.list({ size: 50 });
      }
      let arr = Array.isArray(raw) ? raw : raw?.content || [];
      if (filterType && filterScope) {
        arr = arr.filter((r) => r.scope === filterScope);
      }
      setHistory(arr);
    } catch {
      setHistory([]);
    }
  };

  useEffect(() => {
    loadHistory();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [filterType, filterScope]);

  const generate = async () => {
    setLoading(true);
    setData(null);
    setSavedReport(null);
    setViewingSavedId(null);
    try {
      let analytics;
      switch (reportType) {
        case 'PORTFOLIO':
          analytics = await analyticsApi.getPortfolio();
          break;
        case 'PAR':
          analytics = await analyticsApi.getPar();
          break;
        case 'NPA':
          analytics = await analyticsApi.getNpa();
          break;
        case 'DISBURSEMENT':
          if (!from || !to) {
            toast.error('From / To dates are required for Disbursement report');
            setLoading(false);
            return;
          }
          analytics = await analyticsApi.getDisbursement(from, to);
          break;
        case 'OVERDUE':
          analytics = await analyticsApi.getOverdue();
          break;
        case 'COLLECTION_EFFICIENCY':
          if (!from || !to) {
            toast.error('From / To dates are required for Collection Efficiency');
            setLoading(false);
            return;
          }
          analytics = await analyticsApi.getCollectionEfficiency(from, to);
          break;
        default:
          analytics = null;
      }
      setData(analytics);

      // Persist report metadata (non-fatal if it fails)
      try {
        const saved = await reportsApi.generate({
          reportType,
          scope,
          fromDate: from || null,
          toDate: to || null,
        });
        setSavedReport(saved);
        loadHistory();
      } catch {
        // analytics already loaded; persistence is secondary
      }
      toast.success('Report generated');
    } catch {
      // axios interceptor toasts the error
    } finally {
      setLoading(false);
    }
  };

  const viewSaved = async (row) => {
    setLoading(true);
    setSavedReport(null);
    try {
      const full = await reportsApi.getById(row.reportId);
      // Backend stores metrics as a serialized JSON string on LoanReport.
      // Parse it back into the same shape as a freshly-generated KPI DTO so
      // the type-aware tile renderer can display it.
      let parsed = null;
      const raw = full?.metrics ?? row?.metrics;
      if (typeof raw === 'string') {
        try { parsed = JSON.parse(raw); } catch { parsed = null; }
      } else if (raw && typeof raw === 'object') {
        parsed = raw;
      }
      if (!parsed) {
        toast.error('This report has no stored metrics.');
        return;
      }
      setReportType(full?.reportType || row.reportType);
      setData(parsed);
      setViewingSavedId(row.reportId);
      // bring the rendered card into view
      window.scrollTo({ top: 0, behavior: 'smooth' });
    } catch {
      // axios interceptor already toasts the error
    } finally {
      setLoading(false);
    }
  };

  const handleDelete = async (id) => {
    if (!window.confirm('Delete this saved report?')) return;
    try {
      await reportsApi.delete(id);
      toast.success('Report deleted');
      loadHistory();
    } catch {
      // handled
    }
  };

  const renderBuckets = (buckets) => {
    if (!Array.isArray(buckets) || buckets.length === 0) return null;
    return (
      <div style={{ marginTop: 16 }}>
        <h4 style={{ marginBottom: 8 }}>Delinquency Buckets</h4>
        <div className="table-container">
          <table className="table">
            <thead>
              <tr>
                <th>Bucket</th>
                <th style={{ textAlign: 'right' }}>Accounts</th>
                <th style={{ textAlign: 'right' }}>Overdue Amount</th>
              </tr>
            </thead>
            <tbody>
              {buckets.map((b) => (
                <tr key={b.bucket}>
                  <td><strong>{b.bucket}</strong></td>
                  <td style={{ textAlign: 'right' }}>{Number(b.accountCount || 0).toLocaleString()}</td>
                  <td style={{ textAlign: 'right' }}>{formatCurrency(Number(b.totalOverdueAmount) || 0)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    );
  };

  const renderDisbursementsByMode = (modeMap) => {
    if (!modeMap || typeof modeMap !== 'object') return null;
    const entries = Object.entries(modeMap);
    if (entries.length === 0) return null;
    return (
      <div style={{ marginTop: 16 }}>
        <h4 style={{ marginBottom: 8 }}>Disbursements by Mode</h4>
        <div className="table-container">
          <table className="table">
            <thead>
              <tr>
                <th>Mode</th>
                <th style={{ textAlign: 'right' }}>Amount</th>
              </tr>
            </thead>
            <tbody>
              {entries.map(([mode, amount]) => (
                <tr key={mode}>
                  <td><strong>{mode}</strong></td>
                  <td style={{ textAlign: 'right' }}>{formatCurrency(Number(amount) || 0)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    );
  };

  const renderReport = () => {
    if (!data) return null;
    const fields = FIELD_LABELS[reportType] || [];

    return (
      <div className="card">
        <h3 className="card-title">
          {REPORT_TYPES.find((r) => r.value === reportType)?.label}
        </h3>

        <div className="stats-grid">
          {fields.map(([key, label, type]) => (
            <div
              key={key}
              style={{
                padding: 16,
                background: '#f9fafb',
                borderRadius: 8,
                border: '1px solid #e5e7eb',
              }}
            >
              <div style={{ fontSize: 12, color: '#6b7280', marginBottom: 4 }}>
                {label}
              </div>
              <div style={{ fontSize: 18, fontWeight: 700, color: '#111827' }}>
                {formatValue(data[key], type)}
              </div>
            </div>
          ))}
        </div>

        {reportType === 'OVERDUE' && renderBuckets(data.buckets)}
        {reportType === 'DISBURSEMENT' &&
          renderDisbursementsByMode(data.disbursementsByMode)}

        {savedReport?.reportId && (
          <p className="text-muted" style={{ marginTop: 12, fontSize: 12 }}>
            Saved as Report #{savedReport.reportId}
          </p>
        )}
        {viewingSavedId && (
          <p className="text-muted" style={{ marginTop: 12, fontSize: 12 }}>
            Viewing saved Report #{viewingSavedId}
          </p>
        )}
      </div>
    );
  };

  const needsDates =
    reportType === 'DISBURSEMENT' || reportType === 'COLLECTION_EFFICIENCY';

  return (
    <div>
      <div className="page-header">
        <h1 className="page-title">Reports & Analytics</h1>
        <p className="page-subtitle">Generate KPIs from live data</p>
      </div>

      <div className="card">
        <h3 className="card-title">Generate Report</h3>
        <div className="form-row">
          <div className="form-group">
            <label className="form-label">Report Type *</label>
            <select
              className="form-control"
              value={reportType}
              onChange={(e) => setReportType(e.target.value)}
            >
              {REPORT_TYPES.map((r) => (
                <option key={r.value} value={r.value}>{r.label}</option>
              ))}
            </select>
          </div>
          <div className="form-group">
            <label className="form-label">Scope *</label>
            <select
              className="form-control"
              value={scope}
              onChange={(e) => setScope(e.target.value)}
            >
              {SCOPES.map((s) => (
                <option key={s} value={s}>{s}</option>
              ))}
            </select>
          </div>
        </div>
        <div className="form-row">
          <div className="form-group">
            <label className="form-label">
              From Date {needsDates && '*'}
            </label>
            <input
              type="date"
              className="form-control"
              value={from}
              onChange={(e) => setFrom(e.target.value)}
            />
          </div>
          <div className="form-group">
            <label className="form-label">
              To Date {needsDates && '*'}
            </label>
            <input
              type="date"
              className="form-control"
              value={to}
              onChange={(e) => setTo(e.target.value)}
            />
          </div>
        </div>
        <button className="btn btn-primary" onClick={generate} disabled={loading}>
          {loading ? 'Generating...' : 'Generate Report'}
        </button>
      </div>

      {loading ? (
        <Loader />
      ) : data ? (
        renderReport()
      ) : (
        <EmptyState
          icon={<BarChart3 size={28} strokeWidth={1.6} />}
          title="No report yet"
          message="Pick a report type and click Generate."
        />
      )}

      <div className="card">
        <div className="flex-between mb-4">
          <h3 className="card-title">Saved Reports</h3>
        </div>
        <div className="form-row" style={{ marginBottom: 12 }}>
          <div className="form-group" style={{ maxWidth: 220 }}>
            <label className="form-label">Filter by Type</label>
            <select
              className="form-control"
              value={filterType}
              onChange={(e) => setFilterType(e.target.value)}
            >
              <option value="">All types</option>
              {REPORT_TYPES.map((r) => (
                <option key={r.value} value={r.value}>
                  {r.label}
                </option>
              ))}
            </select>
          </div>
          <div className="form-group" style={{ maxWidth: 220 }}>
            <label className="form-label">Filter by Scope</label>
            <select
              className="form-control"
              value={filterScope}
              onChange={(e) => setFilterScope(e.target.value)}
            >
              <option value="">All scopes</option>
              {SCOPES.map((s) => (
                <option key={s} value={s}>
                  {s}
                </option>
              ))}
            </select>
          </div>
          {(filterType || filterScope) && (
            <div className="form-group" style={{ alignSelf: 'end' }}>
              <button
                className="btn btn-outline btn-sm"
                onClick={() => {
                  setFilterType('');
                  setFilterScope('');
                }}
              >
                Clear filters
              </button>
            </div>
          )}
        </div>
        {history.length === 0 ? (
          <p className="text-muted">
            {filterType || filterScope
              ? 'No saved reports match the current filters.'
              : 'No saved reports.'}
          </p>
        ) : (
          <div className="table-container">
            <table className="table">
              <thead>
                <tr>
                  <th>ID</th>
                  <th>Type</th>
                  <th>Scope</th>
                  <th>Generated By</th>
                  <th>Generated</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {history.map((r) => (
                  <tr
                    key={r.reportId}
                    onClick={() => viewSaved(r)}
                    style={{
                      cursor: 'pointer',
                      background: viewingSavedId === r.reportId ? '#eff6ff' : 'transparent',
                    }}
                    title="Click to view this saved report"
                  >
                    <td>#{r.reportId}</td>
                    <td>
                      <strong>{r.reportType}</strong>
                    </td>
                    <td>{r.scope}{r.scopeValue ? ` (${r.scopeValue})` : ''}</td>
                    <td style={{ fontSize: 13 }}>{r.generatedBy || '-'}</td>
                    <td>{formatDateTime(r.generatedDate || r.generatedAt)}</td>
                    <td onClick={(e) => e.stopPropagation()}>
                      <button
                        className="btn btn-secondary btn-sm"
                        onClick={() => viewSaved(r)}
                        style={{ marginRight: 8 }}
                      >
                        View
                      </button>
                      <button
                        className="btn btn-danger btn-sm"
                        onClick={() => handleDelete(r.reportId)}
                      >
                        Delete
                      </button>
                    </td>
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

export default Reports;
