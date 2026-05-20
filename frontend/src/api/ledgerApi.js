import axiosClient from './axiosClient';
import { SERVICE } from '../utils/constants';

const BASE = `${SERVICE.GL_LEDGER}/api/v1/ledger`;

export const ledgerApi = {
  // POST /api/v1/ledger/entries
  postEntry: (data) => axiosClient.post(`${BASE}/entries`, data),
  // GET /api/v1/ledger/account/{loanAccountId}
  getByAccount: (loanAccountId) =>
    axiosClient.get(`${BASE}/account/${loanAccountId}`),
  // GET /api/v1/ledger/account/{loanAccountId}/type?entryType=...
  getByAccountAndType: (loanAccountId, entryType) =>
    axiosClient.get(`${BASE}/account/${loanAccountId}/type`, {
      params: { entryType },
    }),
  // GET /api/v1/ledger/source?source=...
  getBySource: (source) =>
    axiosClient.get(`${BASE}/source`, { params: { source } }),
  // GET /api/v1/ledger/account/{loanAccountId}/balance
  getBalance: (loanAccountId) =>
    axiosClient.get(`${BASE}/account/${loanAccountId}/balance`),
};
