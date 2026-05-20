import React, { useEffect, useState } from 'react';
import { BookOpen } from 'lucide-react';
import { applicationApi } from '../../api/applicationApi';
import { approvalApi } from '../../api/approvalApi';
import Loader from '../../components/common/Loader';
import Badge from '../../components/common/Badge';
import EmptyState from '../../components/common/EmptyState';
import { formatCurrency, formatDate, formatStatusLabel } from '../../utils/helpers';
import { APPLICATION_STATUS } from '../../utils/constants';

// Decision History shows every APPROVED / REJECTED application along with
// the approver who made the call. The decision itself lives in the
// appraisal-service ApprovalStage table — so for each application we fetch
// its approval-stage history and extract the latest stage that holds a
// final decision. This is an N+1 fetch by design (one call per
// application); for the typical Decision History dataset that's fine, and
// keeps us from touching the loan-app-mngmt-service schema.
//
// Stage records that come back from /approval/{applicationId} carry
// approverId (a userId). We display it as "#10" — username lookup would
// require another cross-service call per row, which isn't worth the
// roundtrip for a history page. Hover the cell to see the same userId.
const DecisionHistory = () => {
  const [rows, setRows] = useState([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const fetch = async () => {
      try {
        const [approved, rejected] = await Promise.all([
          applicationApi.getByStatus(APPLICATION_STATUS.APPROVED).catch(() => []),
          applicationApi.getByStatus(APPLICATION_STATUS.REJECTED).catch(() => []),
        ]);
        const apps = [...(approved || []), ...(rejected || [])];

        // Pull each application's approval history in parallel. allSettled
        // so one missing record doesn't blank the whole table.
        const settled = await Promise.allSettled(
          apps.map((a) =>
            approvalApi.getApprovalHistory(a.applicationId).catch(() => null)
          )
        );

        const enriched = apps.map((a, i) => {
          const result = settled[i];
          const stages =
            result.status === 'fulfilled' && Array.isArray(result.value)
              ? result.value
              : [];
          // Prefer the latest stage with a real decision (Approved / Rejected),
          // fall back to the very latest stage record if none of them carry one.
          const finalStage =
            [...stages]
              .reverse()
              .find(
                (s) =>
                  s &&
                  (s.decision === 'Approved' ||
                    s.decision === 'Rejected' ||
                    s.decision === 'APPROVED' ||
                    s.decision === 'REJECTED')
              ) || stages[stages.length - 1] || null;
          return {
            ...a,
            approverId: finalStage?.approverId ?? null,
            decisionDate: finalStage?.decisionDate ?? null,
          };
        });

        setRows(enriched);
      } catch {
        setRows([]);
      } finally {
        setLoading(false);
      }
    };
    fetch();
  }, []);

  if (loading) return <Loader />;

  return (
    <div>
      <div className="page-header">
        <h1 className="page-title">Decision History</h1>
      </div>

      {rows.length === 0 ? (
        <EmptyState icon={<BookOpen size={28} strokeWidth={1.6} />} title="No decisions yet" />
      ) : (
        <div className="table-container">
          <table className="table">
            <thead>
              <tr>
                <th>App ID</th>
                <th>Customer</th>
                <th>Amount</th>
                <th>Applied</th>
                <th>Approver</th>
                <th>Status</th>
              </tr>
            </thead>
            <tbody>
              {rows.map((a) => (
                <tr key={a.applicationId}>
                  <td>#{a.applicationId}</td>
                  <td>{a.customerName || `#${a.customerId}`}</td>
                  <td>{formatCurrency(a.requestedAmount)}</td>
                  <td>{formatDate(a.applicationDate)}</td>
                  <td title={a.approverId ? `userId ${a.approverId}` : 'No approver record found'}>
                    {a.approverId != null ? `#${a.approverId}` : '—'}
                  </td>
                  <td><Badge status={a.status} label={formatStatusLabel(a.status)} /></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
};

export default DecisionHistory;
