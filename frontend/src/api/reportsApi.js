import axiosClient from './axiosClient';
import { SERVICE } from '../utils/constants';

// ────────────────────────────────────────────────────────────────────
// Reports / analytics - backend: loancore360-analytics + gl-ledger-service.
// Gateway uses discovery locator → prefix with SERVICE.<...>.
// All endpoints silent so dashboards fail quietly on unavailable analytics.
// ────────────────────────────────────────────────────────────────────
const ANALYTICS = `${SERVICE.ANALYTICS}/api/v1/analytics`;
const LEDGER = `${SERVICE.GL_LEDGER}/api/v1/ledger`;
const reportOpts = { silent: true };

export const reportsApi = {
  getDashboardStats: () =>
    axiosClient.get(`${ANALYTICS}/portfolio`, reportOpts),

  getDisbursementReport: (params) =>
    axiosClient.get(`${ANALYTICS}/disbursement`, { params, ...reportOpts }),

  getDelinquencyReport: (params) =>
    axiosClient.get(`${ANALYTICS}/overdue`, { params, ...reportOpts }),

  getNpaReport: (params) =>
    axiosClient.get(`${ANALYTICS}/npa`, { params, ...reportOpts }),

  getPortfolioReport: (params) =>
    axiosClient.get(`${ANALYTICS}/portfolio`, { params, ...reportOpts }),

  // gl-ledger: GET /api/v1/ledger/source?source=...
  getLedgerEntries: (params) =>
    axiosClient.get(`${LEDGER}/source`, { params, ...reportOpts }),
};

// ────────────────────────────────────────────────────────────────────
// Notifications - backend: notification-service.
// SERVICE.NOTIFICATION = /notification-service (the lowercased eureka id).
// ────────────────────────────────────────────────────────────────────
const NOTIF = `${SERVICE.NOTIFICATION}/notifications`;

export const notificationApi = {
  // Silent: "no notifications yet" returns 404, which isn't an error worth toasting.
  getAll: (userId) => axiosClient.get(`${NOTIF}/user/${userId}`, { silent: true }),

  markAsRead: (id) => axiosClient.put(`${NOTIF}/${id}/read`),

  // TODO[backend]: no /notifications/read-all endpoint.
  markAllAsRead: () =>
    Promise.reject(new Error('Mark-all-as-read not implemented on backend yet.')),

  // TODO[backend]: no /notifications/unread-count.
  getUnreadCount: () => Promise.resolve({ data: { count: 0 } }),
};

// ────────────────────────────────────────────────────────────────────
// Users + audit - backend: identity-service.
// ────────────────────────────────────────────────────────────────────
const AUDIT = `${SERVICE.IDENTITY}/audit`;

export const userApi = {
  getAll: () =>
    Promise.reject(new Error('GET /users (list) not implemented on backend yet.')),
  getById: () =>
    Promise.reject(new Error('GET /users/{id} not implemented on backend yet.')),
  create: () =>
    Promise.reject(new Error('Create user - use POST /auth/register on identity-service.')),
  update: () =>
    Promise.reject(new Error('PUT /users/{id} not implemented on backend yet.')),
  delete: () =>
    Promise.reject(new Error('DELETE /users/{id} not implemented on backend yet.')),

  getAuditLogs: (params = {}) => {
    if (params.userId) return axiosClient.get(`${AUDIT}/user/${params.userId}`);
    if (params.action) return axiosClient.get(`${AUDIT}/action/${params.action}`);
    return Promise.reject(
      new Error('GET /audit-logs (list all) not implemented on backend yet - pass {userId} or {action}.')
    );
  },
};
