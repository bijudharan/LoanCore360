import axiosClient from './axiosClient';
import { SERVICE } from '../utils/constants';

// Backend: loan-account-and-disburse-service. Gateway uses discovery locator →
// prefix with SERVICE.LOAN_ACCOUNT (= /loanaccountanddisbursement, the
// lowercased eureka id).
const LA = `${SERVICE.LOAN_ACCOUNT}/loanaccount`;
const DB = `${SERVICE.LOAN_ACCOUNT}/disbursement`;

export const loanAccountApi = {
  // All loan accounts in the bank. Used by Operations dashboard + Loan Accounts page.
  getAll: () => axiosClient.get(LA),

  // Single loan account by its own id.
  getById: (id) => axiosClient.get(`${LA}/${id}`),

  // Loan accounts belonging to a customer. The backend resolves this by
  // bouncing through loan-app-mngmt-service to find the customer's
  // applicationIds, then joining on loan_account. Used by customer's MyLoans.
  getByCustomer: (customerId) =>
    axiosClient.get(`${LA}/customer/${customerId}`),

  // Create a loan account from an approved application (Operations).
  create: (data) => axiosClient.post(`${LA}/create`, data),

  // Close a loan account manually. Backend exposes this as
  // POST /loanaccount/{id}/status with the new status in the body.
  // The previously-wired /disbursement/internal/{id}/close endpoint
  // never existed, so every Close click 404'd silently.
  close: (id) =>
    axiosClient.post(`${LA}/${id}/status`, { status: 'CLOSED' }),

  // Record a disbursement (Operations). Triggers EMI schedule generation
  // server-side, posts a GL ledger entry, and notifies the customer.
  disburse: (loanAccountId, data) =>
    axiosClient.post(`${DB}/disburse`, { loanAccountId, ...data }),

  // Full disbursement history - Operations history page.
  getDisbursements: () => axiosClient.get(DB),

  // Disbursements for a single loan account.
  getDisbursementsByLoan: (loanAccountId) =>
    axiosClient.get(`${DB}/loan/${loanAccountId}`),
};
