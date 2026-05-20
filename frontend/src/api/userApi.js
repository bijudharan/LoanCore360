import axiosClient from './axiosClient';
import { SERVICE } from '../utils/constants';

const BASE = SERVICE.IDENTITY;

export const userApi = {
  // Role-specific dashboard ping endpoints (return text strings).
  pingAdminDashboard: () => axiosClient.get(`${BASE}/users/admin/dashboard`),
  pingBranchDashboard: () => axiosClient.get(`${BASE}/users/branchofficer/dashboard`),
  pingApproverDashboard: () => axiosClient.get(`${BASE}/users/approver/dashboard`),
  pingOperationsDashboard: () => axiosClient.get(`${BASE}/users/operations/dashboard`),
  pingCollectionsDashboard: () => axiosClient.get(`${BASE}/users/collections/dashboard`),
  pingCustomerDashboard: () => axiosClient.get(`${BASE}/users/customer/dashboard`),
};

export const auditApi = {
  // POST /audit/log
  log: (data) => axiosClient.post(`${BASE}/audit/log`, data),
  // GET /audit/user/{userId}
  getByUser: (userId) => axiosClient.get(`${BASE}/audit/user/${userId}`),
  // GET /audit/action/{action}
  getByAction: (action) => axiosClient.get(`${BASE}/audit/action/${action}`),
};
