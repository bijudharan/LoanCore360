import React, { useState, useEffect } from 'react';
import { Search } from 'lucide-react';
import { auditApi } from '../../api/userApi';
import EmptyState from '../../components/common/EmptyState';
import Loader from '../../components/common/Loader';
import { formatDateTime } from '../../utils/helpers';
import { toast } from 'react-toastify';

// Real audit-action names - these are produced by the AuditAspect AOP in each
// backend service as `methodName.toUpperCase()`. Keep this list in sync with
// the @Get/@Post/@Put/@Patch/@Delete methods of the user-facing controllers.
// Internal Feign-target endpoints are NOT audited (excluded in each service's
// AuditAspect pointcut) so they should not appear here.
const COMMON_ACTIONS = [
  // identity-service (AuthController, AuditLogController)
  'LOGIN', 'REGISTER',
  // loan-app-mngmt-service / CustomerController
  'CREATECUSTOMER', 'GETALLCUSTOMERS', 'GETCUSTOMERBYID', 'GETCUSTOMERBYCONTACTINFO',
  'SEARCHCUSTOMERSBYNAME', 'GETCUSTOMERSBYSEGMENT', 'GETCUSTOMERSBYKYCSTATUS',
  'GETCUSTOMERSBYSTATUS', 'COUNTCUSTOMERS', 'GETCUSTOMERSTATISTICS',
  'UPDATECUSTOMER', 'UPDATEKYCSTATUS', 'UPDATECUSTOMERSTATUS', 'LINKUSER',
  'DELETECUSTOMER',
  // loan-app-mngmt-service / LoanApplicationController
  'CREATEAPPLICATION', 'GETALLAPPLICATIONS', 'GETAPPLICATIONBYID',
  'GETAPPLICATIONSBYCUSTOMER', 'GETAPPLICATIONSBYSTATUS',
  'GETAPPLICATIONSBYPRODUCT', 'CHECKELIGIBILITY', 'UPDATEAPPLICATION',
  'SUBMITAPPLICATION', 'UPDATEAPPLICATIONSTATUS', 'UPDATEREMARKS',
  'DELETEAPPLICATION',
  // loan-app-mngmt-service / LoanDocumentController
  'UPLOADDOCUMENT', 'GETDOCUMENTSBYAPPLICATION', 'GETDOCUMENTBYID',
  'DOWNLOADDOCUMENT', 'VERIFYDOCUMENT', 'DELETEDOCUMENT',
  // appraisal-service
  'SUBMITAPPRAISAL', 'GETAPPRAISAL', 'DECIDEAPPROVAL', 'GETAPPROVALHISTORY',
  // loan-account-and-disburse-service
  'CREATELOAN', 'GETALLLOANS', 'GETLOAN', 'UPDATESTATUS', 'DISBURSELOAN',
  // loan-servicing-service
  'RECORDREPAYMENT', 'GETREPAYMENTSBYLOAN', 'GETREPAYMENTBYID', 'GETTOTALREPAID',
  'RECORDACCRUAL', 'GETACCRUALSBYLOAN', 'GETTOTALACCRUEDINTEREST', 'DELETEACCRUAL',
  'GENERATESCHEDULE', 'GETSCHEDULEBYLOAN', 'GETSCHEDULEBYID', 'MARKOVERDUE',
  // product-service
  'ADDCHARGE', 'GETCHARGES', 'UPDATECHARGE', 'DELETECHARGE',
  'ADDRULE', 'UPDATERULE',
  // delinquency-collection-npa-service
  'SYNCSTATUS', 'LOGACTION', 'GETHISTORY', 'RESOLVEDELINQUENCY', 'GETALLOVERDUE',
  // loancore360-analytics
  'GETPORTFOLIOKPI', 'GETPARKPI', 'GETNPAKPI', 'GETDISBURSEMENTKPI',
  'GETOVERDUEREPORT', 'GETCOLLECTIONEFFICIENCY',
  'GENERATEREPORT', 'GETREPORTBYID', 'LISTREPORTS', 'DELETEREPORT',
].sort();

const AuditLogs = () => {
  const [searchType, setSearchType] = useState('user');
  const [query, setQuery] = useState('');
  const [logs, setLogs] = useState([]);
  const [loading, setLoading] = useState(false);
  const [searched, setSearched] = useState(false);

  useEffect(() => {
    loadRecent();
  }, []);

  const loadRecent = async () => {
    setLoading(true);
    setSearched(false);
    try {
      const data = await auditApi.getByAction('LOGIN').catch(() => []);
      setLogs(Array.isArray(data) ? data : []);
    } catch {
      setLogs([]);
    } finally {
      setLoading(false);
    }
  };

  const search = async () => {
    if (!query.trim()) {
      toast.error('Enter a value to search');
      return;
    }
    setLoading(true);
    setSearched(true);
    try {
      const data =
        searchType === 'user'
          ? await auditApi.getByUser(query.trim())
          : await auditApi.getByAction(query.trim());
      setLogs(Array.isArray(data) ? data : []);
      if (!data?.length) toast.info('No audit logs found for that query.');
    } catch {
      setLogs([]);
    } finally {
      setLoading(false);
    }
  };

  const handleKeyDown = (e) => {
    if (e.key === 'Enter') search();
  };

  const renderMetadata = (meta) => {
    if (!meta) return '-';
    if (typeof meta === 'string') {
      try {
        const parsed = JSON.parse(meta);
        return Object.entries(parsed)
          .map(([k, v]) => `${k}: ${v}`)
          .join(' | ');
      } catch {
        return meta;
      }
    }
    if (typeof meta === 'object') {
      return Object.entries(meta)
        .map(([k, v]) => `${k}: ${v}`)
        .join(' | ');
    }
    return String(meta);
  };

  return (
    <div>
      <div className="page-header">
        <h1 className="page-title">Audit Logs</h1>
        <p className="page-subtitle">Track all system actions and user activity</p>
      </div>

      <div className="card">
        <div className="form-row">
          <div className="form-group">
            <label className="form-label">Search By</label>
            <select
              className="form-control"
              value={searchType}
              onChange={(e) => {
                setSearchType(e.target.value);
                setQuery('');
              }}
            >
              <option value="user">User ID</option>
              <option value="action">Action Type</option>
            </select>
          </div>

          <div className="form-group" style={{ flex: 2 }}>
            <label className="form-label">
              {searchType === 'user' ? 'User ID' : 'Action'}
            </label>
            {searchType === 'action' ? (
              <>
                {/* <datalist> gives the user a scrollable, type-to-filter
                    dropdown of all known audit actions while still allowing
                    them to type any custom string the backend might log. */}
                <input
                  type="text"
                  className="form-control"
                  list="audit-actions-list"
                  value={query}
                  onChange={(e) => setQuery(e.target.value.toUpperCase())}
                  onKeyDown={handleKeyDown}
                  placeholder="Type to search (e.g. LOGIN, CREATEAPPLICATION)…"
                />
                <datalist id="audit-actions-list">
                  {COMMON_ACTIONS.map((a) => (
                    <option key={a} value={a} />
                  ))}
                </datalist>
              </>
            ) : (
              <input
                type="number"
                className="form-control"
                value={query}
                onChange={(e) => setQuery(e.target.value)}
                onKeyDown={handleKeyDown}
                placeholder="e.g. 1"
              />
            )}
          </div>

          <div className="form-group" style={{ display: 'flex', alignItems: 'flex-end', gap: 8 }}>
            <button className="btn btn-primary" onClick={search} disabled={loading}>
              {loading ? 'Searching...' : 'Search'}
            </button>
            <button
              className="btn btn-secondary"
              onClick={loadRecent}
              disabled={loading}
              title="Load recent LOGIN events"
            >
              Recent
            </button>
          </div>
        </div>
      </div>

      <div className="card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
          <h3 className="card-title" style={{ margin: 0 }}>
            {searched ? 'Search Results' : 'Recent Activity'}{' '}
            {logs.length > 0 && (
              <span style={{ fontSize: 13, fontWeight: 400, color: '#6b7280' }}>
                ({logs.length} record{logs.length !== 1 ? 's' : ''})
              </span>
            )}
          </h3>
        </div>

        {loading ? (
          <Loader />
        ) : logs.length === 0 ? (
          <EmptyState
            icon={<Search size={28} strokeWidth={1.6} />}
            title="No results"
            message={searched ? 'No audit logs matched your query.' : 'Run a search or click Recent.'}
          />
        ) : (
          <div className="table-container">
            <table className="table">
              <thead>
                <tr>
                  <th>#</th>
                  <th>Timestamp</th>
                  <th>User ID</th>
                  <th>Action</th>
                  <th>Resource</th>
                  <th>Details</th>
                </tr>
              </thead>
              <tbody>
                {logs.map((l) => (
                  <tr key={l.auditId || l.id}>
                    <td style={{ color: '#9ca3af', fontSize: 12 }}>#{l.auditId || l.id}</td>
                    <td style={{ whiteSpace: 'nowrap', fontSize: 13 }}>{formatDateTime(l.timestamp)}</td>
                    <td>
                      <span style={{ fontWeight: 600 }}>#{l.userId}</span>
                      {l.userName && (
                        <span style={{ display: 'block', fontSize: 11, color: '#6b7280' }}>{l.userName}</span>
                      )}
                    </td>
                    <td>
                      <span
                        style={{
                          background: l.action?.includes('LOGIN') ? '#d1fae5' : '#e0e7ff',
                          color: l.action?.includes('LOGIN') ? '#065f46' : '#3730a3',
                          padding: '2px 8px',
                          borderRadius: 12,
                          fontSize: 12,
                          fontWeight: 600,
                          whiteSpace: 'nowrap',
                        }}
                      >
                        {l.action}
                      </span>
                    </td>
                    <td style={{ fontSize: 13 }}>{l.resource || '-'}</td>
                    <td style={{ maxWidth: 320, fontSize: 12, color: '#6b7280', wordBreak: 'break-word' }}>
                      {renderMetadata(l.metadata)}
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

export default AuditLogs;
