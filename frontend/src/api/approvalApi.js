import axiosClient from './axiosClient';
import { SERVICE } from '../utils/constants';

// Backend: appraisal-service (handles /appraisal/** + /approval/**).
// loan-app-mngmt-service owns /api/v1/applications/**.
// Both go through gateway via discovery locator.
const APPRAISAL = `${SERVICE.APPRAISAL}/appraisal`;
const APPROVAL = `${SERVICE.APPRAISAL}/approval`;
const APPS = `${SERVICE.LOAN_APP}/api/v1/applications`;

export const approvalApi = {
  // Applications waiting on the approver's action. Only UNDER_REVIEW counts -
  // anything still SUBMITTED is either (a) waiting on the appraisal-service
  // auto-trigger or (b) was returned by the approver to the branch officer
  // for more info, and shouldn't show up in their queue again until the
  // branch officer pushes it back to UNDER_REVIEW.
  getPendingApplications: async () => {
    const data = await axiosClient
      .get(`${APPS}/status/UNDER_REVIEW`)
      .catch(() => []);
    return Array.isArray(data) ? data : (data?.content || []);
  },

  // silent: 404 = approver hasn't saved an appraisal yet, normal case.
  getAppraisal: (applicationId) =>
    axiosClient.get(`${APPRAISAL}/${applicationId}`, { silent: true }),

  // Backend: POST /appraisal/submit - required: applicationId, analystId, score, appraisedDate.
  createAppraisal: (applicationId, analystId, data) =>
    axiosClient.post(`${APPRAISAL}/submit`, {
      applicationId,
      analystId,
      score: data.score,
      remarks: data.remarks,
      appraisedDate: new Date().toISOString().slice(0, 10),
    }),

  // Backend: POST /approval/decide - Decision enum: Pending / Approved / Rejected / SentBack.
  approve: (applicationId, approverId, data) =>
    axiosClient.post(`${APPROVAL}/decide`, {
      applicationId,
      approverId,
      stageName: 'CreditApproval',
      decision: 'Approved',
      notes: data.notes,
    }),
  reject: (applicationId, approverId, data) =>
    axiosClient.post(`${APPROVAL}/decide`, {
      applicationId,
      approverId,
      stageName: 'CreditApproval',
      decision: 'Rejected',
      notes: data.notes,
    }),
  return: (applicationId, approverId, data) =>
    axiosClient.post(`${APPROVAL}/decide`, {
      applicationId,
      approverId,
      stageName: 'CreditApproval',
      decision: 'SentBack',
      notes: data.notes,
    }),

  getApprovalHistory: (applicationId) =>
    axiosClient.get(`${APPROVAL}/${applicationId}`),
};
