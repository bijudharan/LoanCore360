import React, { useState } from 'react';
import {
  Search,
  Wallet,
  ArrowDownCircle,
  ArrowUpCircle,
  Filter,
} from 'lucide-react';
import { ledgerApi } from '../../api/ledgerApi';
import Loader from '../../components/common/Loader';
import EmptyState from '../../components/common/EmptyState';
import Badge from '../../components/common/Badge';
import { formatCurrency, formatDate } from '../../utils/helpers';
import { toast } from 'react-toastify';

// Read-only ledger browser shared by Operations and Admin. The backend
// already permits GET for both roles (gl-ledger-service SecurityConfig);
// previously the frontend only wrapped the endpoints in ledgerApi.js and
// never built a page for them. POST is excluded by design - posting is
// done automatically by Disbursement + Repayment flows, not manually here.
const LedgerBrowser = () => {
  const [accountId, setAccountId] = useState('');
  const [entries, setEntries] = useState([]);
  const [balance, setBalance] = useState(null);
  const [loading, setLoading] = useState(false);
  const [filterType, setFilterType] = useState(''); // '' | 'DEBIT' | 'CREDIT'
  const [filterSource, setFilterSource] = useState(''); // '' | 'DISBURSEMENT' | 'REPAYMENT' | 'CHARGE' | ...
  const [hasSearched, setHasSearched] = useState(false);

  const runSearch = async (e) => {
    if (e) e.preventDefault();
    if (!accountId) {
      toast.error('Enter a loan account ID first');
      return;
    }
    setLoading(true);
    setHasSearched(true);
    try {
      // Two queries in parallel: the entry list (filtered by type if the user
      // picked one) and the running balance for the same account.
      const [entriesResp, balanceResp] = await Promise.all([
        filterType
          ? ledgerApi.getByAccountAndType(accountId, filterType)
          : ledgerApi.getByAccount(accountId),
        ledgerApi.getBalance(accountId).catch(() => null),
      ]);
      let list = Array.isArray(entriesResp)
        ? entriesResp
        : (entriesResp?.content || []);
      // Client-side source filter - the backend exposes /source as a
      // separate endpoint but it isn't scoped to one account, so we filter
      // here to keep the UX coherent ("entries for THIS loan, filtered by
      // source").
      if (filterSource) {
        list = list.filter((e) => e.source === filterSource);
      }
      setEntries(list);
      setBalance(balanceResp);
    } catch {
      setEntries([]);
      setBalance(null);
    } finally {
      setLoading(false);
    }
  };

  // Unique source values across the loaded entry list - feeds the source
  // filter dropdown so it only shows sources that actually exist for this
  // loan, instead of a hardcoded list that might drift from backend reality.
  const sourceOptions = Array.from(
    new Set(entries.map((e) => e.source).filter(Boolean))
  );

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Ledger Browser</h1>
          <p className="page-subtitle">
            Read-only view of GL entries for a loan account. Posting is
            automatic on disbursement / repayment and cannot be done here.
          </p>
        </div>
      </div>

      <div className="card">
        <form onSubmit={runSearch}>
          <div className="form-row" style={{ alignItems: 'end' }}>
            <div className="form-group" style={{ flex: 2 }}>
              <label className="form-label">Loan Account ID *</label>
              <input
                type="number"
                className="form-control"
                placeholder="e.g. 4"
                value={accountId}
                onChange={(e) => setAccountId(e.target.value)}
                required
              />
            </div>
            <div className="form-group" style={{ flex: 1 }}>
              <label className="form-label">Entry Type</label>
              <select
                className="form-control"
                value={filterType}
                onChange={(e) => setFilterType(e.target.value)}
              >
                <option value="">All</option>
                <option value="DEBIT">Debit only</option>
                <option value="CREDIT">Credit only</option>
              </select>
            </div>
            <div className="form-group" style={{ flex: 1 }}>
              <label className="form-label">Source</label>
              <select
                className="form-control"
                value={filterSource}
                onChange={(e) => setFilterSource(e.target.value)}
                disabled={sourceOptions.length === 0}
                title={
                  sourceOptions.length === 0
                    ? 'Run a search first to populate sources'
                    : ''
                }
              >
                <option value="">All</option>
                {sourceOptions.map((s) => (
                  <option key={s} value={s}>
                    {s}
                  </option>
                ))}
              </select>
            </div>
            <div className="form-group" style={{ flex: 0 }}>
              <button
                type="submit"
                className="btn btn-primary"
                style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}
              >
                <Search size={16} strokeWidth={1.8} />
                Search
              </button>
            </div>
          </div>
        </form>
      </div>

      {hasSearched && balance != null && (
        <div className="card">
          <div
            style={{
              display: 'flex',
              alignItems: 'center',
              gap: 12,
              fontSize: 14,
            }}
          >
            <Wallet size={20} strokeWidth={1.6} />
            <span className="text-muted">Net balance for this account:</span>
            <strong style={{ fontSize: 18 }}>
              {typeof balance === 'object'
                ? formatCurrency(balance.balance ?? balance.amount ?? 0)
                : formatCurrency(balance)}
            </strong>
            <span className="text-muted" style={{ fontSize: 12, marginLeft: 8 }}>
              (debits − credits, computed server-side)
            </span>
          </div>
        </div>
      )}

      {loading ? (
        <Loader />
      ) : !hasSearched ? (
        <EmptyState
          icon={<Filter size={28} strokeWidth={1.6} />}
          title="Run a search"
          message="Enter a loan account ID above to view its ledger entries and running balance."
        />
      ) : entries.length === 0 ? (
        <EmptyState
          icon={<Wallet size={28} strokeWidth={1.6} />}
          title="No ledger entries"
          message="No entries found for this account with the selected filters."
        />
      ) : (
        <div className="table-container">
          <table className="table">
            <thead>
              <tr>
                <th>Entry ID</th>
                <th>Date</th>
                <th>Type</th>
                <th>Amount</th>
                <th>Source</th>
                <th>Reference</th>
                <th>Narrative</th>
              </tr>
            </thead>
            <tbody>
              {entries.map((e) => (
                <tr key={e.entryId}>
                  <td>#{e.entryId}</td>
                  <td>{formatDate(e.entryDate)}</td>
                  <td>
                    {e.entryType === 'DEBIT' ? (
                      <span
                        style={{
                          display: 'inline-flex',
                          alignItems: 'center',
                          gap: 4,
                          color: '#dc2626',
                        }}
                      >
                        <ArrowUpCircle size={14} strokeWidth={1.8} />
                        DEBIT
                      </span>
                    ) : (
                      <span
                        style={{
                          display: 'inline-flex',
                          alignItems: 'center',
                          gap: 4,
                          color: '#16a34a',
                        }}
                      >
                        <ArrowDownCircle size={14} strokeWidth={1.8} />
                        CREDIT
                      </span>
                    )}
                  </td>
                  <td>
                    <strong>{formatCurrency(e.amount)}</strong>
                  </td>
                  <td>
                    {e.source ? <Badge status={e.source} /> : '-'}
                  </td>
                  <td>{e.referenceId ? `#${e.referenceId}` : '-'}</td>
                  <td>{e.narrative || '-'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
};

export default LedgerBrowser;
