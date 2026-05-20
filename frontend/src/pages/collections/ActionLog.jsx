import React, { useEffect, useState, useCallback } from 'react';
import { useLocation } from 'react-router-dom';
import { Phone, RefreshCw, MessageSquare } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { collectionsApi } from '../../api/collectionsApi';
import Loader from '../../components/common/Loader';
import EmptyState from '../../components/common/EmptyState';
import Badge from '../../components/common/Badge';
import { formatDateTime } from '../../utils/helpers';

// Action Log — defaults to "my actions" across every loan this officer has
// touched. The optional loan-id filter narrows to a single loan. The data
// is server-scoped: officer A cannot see officer B's notes even if they
// type loan IDs by hand. ADMINs see every officer's actions globally.
const ActionLog = () => {
  const location = useLocation();
  const { user } = useAuth();
  const [actions, setActions] = useState([]);
  const [loading, setLoading] = useState(true);
  const [loanFilter, setLoanFilter] = useState('');
  // Persisted only in component memory - the URL stays clean. Filter is
  // client-side because the backend's per-officer scoping already restricts
  // the raw list to the safe-to-show rows.
  const filtered = loanFilter
    ? actions.filter((a) => String(a.loanAccountId) === String(loanFilter).trim())
    : actions;

  const isAdmin = user?.role === 'ADMIN';

  const loadActions = useCallback(async () => {
    setLoading(true);
    try {
      const data = await collectionsApi.getMyActions();
      setActions(Array.isArray(data) ? data : (data?.content || []));
    } catch {
      // axios interceptor toasts the error
      setActions([]);
    } finally {
      setLoading(false);
    }
  }, []);

  // Re-fetch on every navigation to this page and on tab focus. Officers
  // often record an action from the Overdue Accounts page in a different
  // tab; the Action Log should reflect it when they come back here.
  useEffect(() => {
    loadActions();
  }, [loadActions, location.key]);

  useEffect(() => {
    const onFocus = () => loadActions();
    window.addEventListener('focus', onFocus);
    return () => window.removeEventListener('focus', onFocus);
  }, [loadActions]);

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Collection Action Log</h1>
          <p className="page-subtitle">
            {isAdmin
              ? 'Bank-wide view of every Collections action across every officer (ADMIN).'
              : 'Every call, visit, email, and notice you have recorded, across all loans you have worked on. Other officers cannot see your notes; you cannot see theirs.'}
          </p>
        </div>
        <button
          type="button"
          className="btn btn-outline"
          onClick={loadActions}
          title="Re-fetch the action log"
          style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}
        >
          <RefreshCw size={16} strokeWidth={1.8} />
          Refresh
        </button>
      </div>

      <div className="card">
        <div className="form-row">
          <div className="form-group" style={{ maxWidth: 260 }}>
            <label className="form-label">Filter by Loan Account ID</label>
            <input
              type="number"
              className="form-control"
              value={loanFilter}
              onChange={(e) => setLoanFilter(e.target.value)}
              placeholder="e.g. 5 (leave blank for all)"
            />
          </div>
          {loanFilter && (
            <div className="form-group" style={{ alignSelf: 'end' }}>
              <button
                type="button"
                className="btn btn-outline btn-sm"
                onClick={() => setLoanFilter('')}
              >
                Clear filter
              </button>
            </div>
          )}
        </div>
      </div>

      {loading ? (
        <Loader />
      ) : filtered.length === 0 ? (
        <EmptyState
          icon={<Phone size={28} strokeWidth={1.6} />}
          title={loanFilter ? 'No actions for this loan' : 'No actions yet'}
          message={
            loanFilter
              ? `You haven't recorded any action for loan #${loanFilter}.`
              : 'Record a call, visit, email, or notice from the Overdue Accounts page and it will appear here.'
          }
        />
      ) : (
        <div className="card">
          <div className="flex-between mb-4">
            <h3 className="card-title">
              {isAdmin ? 'All actions' : 'My actions'} ({filtered.length})
            </h3>
          </div>
          <div className="table-container">
            <table className="table">
              <thead>
                <tr>
                  <th>Action ID</th>
                  <th>Date</th>
                  <th>Loan</th>
                  <th>Type</th>
                  <th>Notes</th>
                  {isAdmin && <th>Recorded by</th>}
                </tr>
              </thead>
              <tbody>
                {filtered.map((a) => (
                  <tr key={a.actionId}>
                    <td>#{a.actionId}</td>
                    <td>{formatDateTime(a.actionDate)}</td>
                    <td>
                      <strong>LN-{a.loanAccountId}</strong>
                    </td>
                    <td>
                      <span
                        style={{
                          display: 'inline-flex',
                          alignItems: 'center',
                          gap: 4,
                        }}
                      >
                        <MessageSquare size={14} strokeWidth={1.8} />
                        <Badge status={a.actionType} />
                      </span>
                    </td>
                    <td style={{ maxWidth: 360, whiteSpace: 'pre-wrap' }}>
                      {a.notes || '-'}
                    </td>
                    {isAdmin && (
                      <td>
                        {a.createdByUsername || (
                          a.createdByUserId
                            ? `User #${a.createdByUserId}`
                            : <span className="text-muted">system / legacy</span>
                        )}
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </div>
  );
};

export default ActionLog;
