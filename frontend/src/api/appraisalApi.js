import axiosClient from './axiosClient';
import { SERVICE } from '../utils/constants';

const BASE = SERVICE.APPRAISAL;

export const appraisalApi = {
  // POST /appraisal/submit
  submit: (data) => axiosClient.post(`${BASE}/appraisal/submit`, data),
  // GET /appraisal/{applicationId}
  getByApplication: (applicationId) =>
    axiosClient.get(`${BASE}/appraisal/${applicationId}`),
};

export const approvalApi = {
  // POST /approval/decide
  decide: (data) => axiosClient.post(`${BASE}/approval/decide`, data),
  // GET /approval/{applicationId}
  getByApplication: (applicationId) =>
    axiosClient.get(`${BASE}/approval/${applicationId}`),
};
