import axios from 'axios';
import { toast } from 'react-toastify';

const axiosClient = axios.create({
  baseURL: 'http://localhost:8888',
  headers: { 'Content-Type': 'application/json' },
  timeout: 15000,
});

// Request interceptor - attach JWT.
axiosClient.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('token');
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error)
);

// ────────────────────────────────────────────────────────────────────────────
// Response interceptor
//
// 1. Unwrap the standard ApiResponse envelope so callers get `data` directly.
// 2. Globally turn backend errors into a tasteful UX:
//      • Silent for `silent: true` callers (expected 404s during lookups).
//      • Silent for 401 / 403 - we log out & redirect on session expiry, and
//        permission errors should never reach the user in a finished demo.
//      • Single user-friendly toast for genuine "the server choked" cases.
//      • Surface ONLY the backend's own user-facing messages (BusinessException
//        text). We never show raw stack-trace gibberish like "Request failed
//        with status code 422" to the end user.
// ────────────────────────────────────────────────────────────────────────────

const FRIENDLY_FALLBACK = "We couldn't complete that just now. Please try again.";

// A message is "user-friendly" if it's a short business-rule sentence - not
// an HTTP status string or a JSON parse error. The backend's BusinessException
// returns short prose sentences ("Only DRAFT applications can be deleted.")
// which are safe to display verbatim.
const looksLikeBusinessMessage = (msg) => {
  if (!msg || typeof msg !== 'string') return false;
  if (/^Request failed with status code/i.test(msg)) return false;
  if (/^Network Error$/i.test(msg)) return false;
  if (msg.length > 200) return false;
  if (/^\s*[{[]/.test(msg)) return false; // looks like JSON
  return true;
};

axiosClient.interceptors.response.use(
  (response) => {
    const body = response.data;
    if (
      body &&
      typeof body === 'object' &&
      'success' in body &&
      'data' in body &&
      'timestamp' in body
    ) {
      return body.data;
    }
    return body;
  },
  (error) => {
    const status = error.response?.status;
    const backendMessage = error.response?.data?.message;
    const url = error.config?.url || '';

    // Caller explicitly asked for silence (e.g. "does this customer exist yet?"
    // probe calls that 404 on first run).
    if (error.config?.silent) {
      return Promise.reject(error);
    }

    // Auth flow handling - never show raw 401 to the user.
    if (status === 401) {
      if (!url.includes('/auth/login') && !url.includes('/auth/register')) {
        localStorage.removeItem('token');
        localStorage.removeItem('user');
        localStorage.removeItem('customerId');
        // Don't toast - the redirect to /login is signal enough. Toasts
        // saying "session expired" feel apologetic and toy-like.
        if (window.location.pathname !== '/login') {
          window.location.href = '/login';
        }
      } else {
        // On the login page itself, surface only a clean business message
        // (e.g. "Invalid credentials"). Never the raw HTTP string.
        if (looksLikeBusinessMessage(backendMessage)) {
          toast.error(backendMessage);
        } else {
          toast.error('Invalid username or password.');
        }
      }
      return Promise.reject(error);
    }

    // Permission errors should never surface in a polished UI. The user
    // landed somewhere they shouldn't have; just log and silently reject.
    if (status === 403) {
      // eslint-disable-next-line no-console
      console.warn('[axios] 403 on', url);
      return Promise.reject(error);
    }

    // 404s mostly come from "fetch X by Y" lookups that legitimately found
    // nothing - same handling as silent.
    if (status === 404) {
      return Promise.reject(error);
    }

    // 422 = a business rule was violated. The backend hands us a clean
    // sentence in `message` - that's safe to show.
    if (status === 422 && looksLikeBusinessMessage(backendMessage)) {
      toast.error(backendMessage);
      return Promise.reject(error);
    }

    // 409 = uniqueness conflict (e.g. registering with an email or username
    // that already exists). The backend hands us a specific actionable
    // sentence - surface it instead of the generic fallback.
    if (status === 409) {
      toast.error(
        looksLikeBusinessMessage(backendMessage) ? backendMessage : FRIENDLY_FALLBACK
      );
      return Promise.reject(error);
    }

    // 400 = bad request. Show backend message if it's clean prose; otherwise
    // a generic friendly line.
    if (status === 400) {
      toast.error(
        looksLikeBusinessMessage(backendMessage) ? backendMessage : FRIENDLY_FALLBACK
      );
      return Promise.reject(error);
    }

    // 5xx + network failure - generic line, no scary "Server error" text.
    // eslint-disable-next-line no-console
    console.error('[axios] downstream error', { status, url, error });
    toast.error(FRIENDLY_FALLBACK);
    return Promise.reject(error);
  }
);

export default axiosClient;
