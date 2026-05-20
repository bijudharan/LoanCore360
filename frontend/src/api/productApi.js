import axiosClient from './axiosClient';
import { SERVICE } from '../utils/constants';

// Backend: product-service. Gateway uses discovery locator → prefix with
// SERVICE.PRODUCT (= /product-service).
const BASE = `${SERVICE.PRODUCT}/api/v1/loan-products`;

export const productApi = {
  getAll: (params) => axiosClient.get(BASE, { params }),
  getById: (id) => axiosClient.get(`${BASE}/${id}`),
  // Backend: GET /api/v1/loan-products/by-status?status=ACTIVE
  // Used by Branch officer's New Application form so the dropdown only lists
  // products customers can actually take out a loan on.
  getByStatus: (status) =>
    axiosClient.get(`${BASE}/by-status`, { params: { status } }),
  create: (data) => axiosClient.post(BASE, data),
  update: (id, data) => axiosClient.put(`${BASE}/${id}`, data),

  // Backend rejects DELETE on ACTIVE products with HTTP 422. Transition to
  // INACTIVE (or RETIRED) via this endpoint first, then call delete().
  // Status is a query-string param on the backend, not a body field.
  changeStatus: (id, status) =>
    axiosClient.patch(`${BASE}/${id}/status`, null, { params: { status } }),

  delete: (id) => axiosClient.delete(`${BASE}/${id}`),

  getInterestRules: (productId) =>
    axiosClient.get(`${BASE}/${productId}/interest-rules`),
  // Returns the SINGLE currently-effective rule (today is between
  // effectiveFrom and effectiveTo). silent: a fresh product with no rule yet
  // 404s here - the caller falls back to the product's own interestMethod hint.
  getCurrentInterestRule: (productId) =>
    axiosClient.get(`${BASE}/${productId}/interest-rules/current`, { silent: true }),
  addInterestRule: (productId, data) =>
    axiosClient.post(`${BASE}/${productId}/interest-rules`, data),
  // Admin-only on the backend (see product-service SecurityConfig).
  // The schema allows only one active rule per product at a time, so admins
  // need a delete path - otherwise a typo'd rate is stuck forever.
  deleteInterestRule: (productId, ruleId) =>
    axiosClient.delete(`${BASE}/${productId}/interest-rules/${ruleId}`),

  getChargeRules: (productId) =>
    axiosClient.get(`${BASE}/${productId}/charge-rules`),
  addChargeRule: (productId, data) =>
    axiosClient.post(`${BASE}/${productId}/charge-rules`, data),
  deleteChargeRule: (productId, chargeId) =>
    axiosClient.delete(`${BASE}/${productId}/charge-rules/${chargeId}`),
};

// Alias for components that import { interestRuleApi } directly.
export const interestRuleApi = {
  current: (productId) => productApi.getCurrentInterestRule(productId),
  list: (productId) => productApi.getInterestRules(productId),
  add: (productId, data) => productApi.addInterestRule(productId, data),
};
