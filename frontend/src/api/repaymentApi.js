import axiosClient from './axiosClient';
import { SERVICE } from '../utils/constants';

// Backend: loan-servicing-service. Gateway uses discovery locator → prefix
// with SERVICE.LOAN_SERVICING (= /loan-servicing-service).
const BASE = `${SERVICE.LOAN_SERVICING}/api/v1`;

export const repaymentApi = {
  // Schedule
  getSchedule: (loanAccountId) =>
    axiosClient.get(`${BASE}/schedules/loan/${loanAccountId}`),

  generateSchedule: (loanAccountId) =>
    axiosClient.post(`${BASE}/schedules/generate`, { loanAccountId }),

  // Sweeps every DUE installment whose dueDate is before today and flips
  // it to OVERDUE. Operations runs this end-of-day so the Collections
  // dashboard reflects reality before the team starts work the next morning.
  // Backend: POST /api/v1/schedules/mark-overdue (OPERATIONS, ADMIN).
  markOverdue: () =>
    axiosClient.post(`${BASE}/schedules/mark-overdue`),

  // Repayments
  getRepayments: (loanAccountId) =>
    axiosClient.get(`${BASE}/repayments/loan/${loanAccountId}`),

  recordRepayment: (loanAccountId, data) =>
    axiosClient.post(`${BASE}/repayments`, { loanAccountId, ...data }),

  // Interest accrual
  getAccruals: (loanAccountId) =>
    axiosClient.get(`${BASE}/accruals/loan/${loanAccountId}`),

  postAccrual: (loanAccountId, data) =>
    axiosClient.post(`${BASE}/accruals`, { loanAccountId, ...data }),
};

// Alias for components that import { scheduleApi } directly.
export const scheduleApi = {
  getByLoan: (loanAccountId) => repaymentApi.getSchedule(loanAccountId),
  generate: (loanAccountId) => repaymentApi.generateSchedule(loanAccountId),
  markOverdue: () => repaymentApi.markOverdue(),
};
