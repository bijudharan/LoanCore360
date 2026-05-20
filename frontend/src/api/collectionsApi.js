import axiosClient from './axiosClient';
import { SERVICE } from '../utils/constants';

// Backend: delinquency-collection-npa-service.
// Eureka service id: delinquency-collections-npamodule (see SERVICE.COLLECTIONS).
// Available backend endpoints:
//   GET    /api/collections/overdue                  ← list all non-resolved
//   POST   /api/collections/sync-status/{loanId}
//   POST   /api/collections/actions
//   GET    /api/collections/history/{loanId}
//   PATCH  /api/collections/resolve/{loanId}
//   GET    /api/collections/internal/analytics/overdue-report
const BASE = `${SERVICE.COLLECTIONS}/api/collections`;

export const collectionsApi = {
  // Analytics summary - Map response, not a list.
  getDelinquencyRecords: (params) =>
    axiosClient.get(`${BASE}/internal/analytics/overdue-report`, { params }),

  getDelinquencyByLoan: (loanAccountId) =>
    axiosClient.get(`${BASE}/history/${loanAccountId}`),

  // List of non-resolved delinquency records (Collections dashboard).
  // Fields: loanId, dpd, currentBucket, accountStatus.
  getOverdueAccounts: () => axiosClient.get(`${BASE}/overdue`),

  recordAction: (loanAccountId, data) =>
    axiosClient.post(`${BASE}/actions`, { loanAccountId, ...data }),

  getActions: (loanAccountId) =>
    axiosClient.get(`${BASE}/history/${loanAccountId}`),

  // No PATCH bucket endpoint; closest is sync-status which recomputes from DPD.
  updateBucket: (loanAccountId) =>
    axiosClient.post(`${BASE}/sync-status/${loanAccountId}`),

  // PATCH /api/collections/resolve/{loanId} - clears the delinquency record
  // and returns the loan to current (DPD=0, bucket=0-30, status=RESOLVED).
  resolve: (loanAccountId) =>
    axiosClient.patch(`${BASE}/resolve/${loanAccountId}`),

  // POST /api/collections/notify/{loanId} - send a free-form message from the
  // Collections officer to the customer. Body: { message }. The customer
  // sees it on their Notifications page; the backend also writes a
  // CollectionAction of type EMAIL for the audit trail.
  notify: (loanAccountId, message) =>
    axiosClient.post(`${BASE}/notify/${loanAccountId}`, { message }),

  // POST /api/collections/sync-all - end-of-day sweep. Walks every active
  // loan, recomputes DPD, writes delinquency rows, flips NPAs where DPD
  // crossed 90, propagates NPA across each customer's ACTIVE siblings, and
  // auto-resolves fully repaid loans. Allowed for OPERATIONS in addition to
  // COLLECTIONS + ADMIN, since Operations chains this after the schedule
  // Mark-Overdue sweep. Returns a summary object.
  syncAll: () => axiosClient.post(`${BASE}/sync-all`),

  // GET /api/collections/my-actions - every action the calling officer
  // recorded, across all loans, newest first. ADMIN sees the bank-wide
  // feed instead. Scoping is server-side: an officer cannot peek at
  // another officer's notes by tampering with this call.
  getMyActions: () => axiosClient.get(`${BASE}/my-actions`),
};
