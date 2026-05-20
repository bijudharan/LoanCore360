import axiosClient from './axiosClient';
import { SERVICE } from '../utils/constants';

// Backend: notification-service (NotificationController)
//   POST /notifications/internal              → create (body: NotificationRequest)
//   GET  /notifications/user/{userId}         → list user's notifications
//   PUT  /notifications/{notificationId}/read → mark as read
// Via gateway: /notification-service/<above>
const BASE = `${SERVICE.NOTIFICATION}/notifications`;

export const notificationApi = {
  // POST /notifications/internal - body: { userId, message, category, status }
  create: (payload) => axiosClient.post(`${BASE}/internal`, payload),

  // GET /notifications/user/{userId} - silent so a new user with zero
  // notifications doesn't pop a toast on every page mount.
  getByUser: (userId) =>
    axiosClient.get(`${BASE}/user/${userId}`, { silent: true }),

  // PUT /notifications/{notificationId}/read
  markRead: (notificationId) =>
    axiosClient.put(`${BASE}/${notificationId}/read`),

  // DELETE /notifications/{notificationId}
  delete: (notificationId) =>
    axiosClient.delete(`${BASE}/${notificationId}`),

  // DELETE /notifications/user/{userId} - clear all for this user
  deleteAll: (userId) =>
    axiosClient.delete(`${BASE}/user/${userId}`),
};
