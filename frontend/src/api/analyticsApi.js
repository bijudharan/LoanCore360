import axiosClient from './axiosClient';
import { SERVICE } from '../utils/constants';

const BASE = SERVICE.ANALYTICS;

export const analyticsApi = {
  // GET /api/v1/analytics/portfolio
  getPortfolio: () => axiosClient.get(`${BASE}/api/v1/analytics/portfolio`),
  // GET /api/v1/analytics/par
  getPar: () => axiosClient.get(`${BASE}/api/v1/analytics/par`),
  // GET /api/v1/analytics/npa
  getNpa: () => axiosClient.get(`${BASE}/api/v1/analytics/npa`),
  // GET /api/v1/analytics/disbursement?from=&to=
  getDisbursement: (from, to) =>
    axiosClient.get(`${BASE}/api/v1/analytics/disbursement`, { params: { from, to } }),
  // GET /api/v1/analytics/overdue
  getOverdue: () => axiosClient.get(`${BASE}/api/v1/analytics/overdue`),
  // GET /api/v1/analytics/collection-efficiency?from=&to=
  getCollectionEfficiency: (from, to) =>
    axiosClient.get(`${BASE}/api/v1/analytics/collection-efficiency`, {
      params: { from, to },
    }),
};

export const reportsApi = {
  // POST /api/v1/reports/generate
  generate: (data) => axiosClient.post(`${BASE}/api/v1/reports/generate`, data),
  // GET /api/v1/reports/{id}
  getById: (id) => axiosClient.get(`${BASE}/api/v1/reports/${id}`),
  // GET /api/v1/reports?page=&size=
  list: (params = {}) => axiosClient.get(`${BASE}/api/v1/reports/`, { params }),
  // GET /api/v1/reports/scope/{scope}
  getByScope: (scope) => axiosClient.get(`${BASE}/api/v1/reports/scope/${scope}`),
  // GET /api/v1/reports/type/{type}
  getByType: (type) => axiosClient.get(`${BASE}/api/v1/reports/type/${type}`),
  // DELETE /api/v1/reports/{id}
  delete: (id) => axiosClient.delete(`${BASE}/api/v1/reports/${id}`),
};
