import axiosClient from './axiosClient';
import { SERVICE } from '../utils/constants';

// Backend: loan-app-mngmt-service. Gateway uses discovery locator → prefix all
// URLs with SERVICE.LOAN_APP (= /loancore360-m22, the lowercased eureka id).
const BASE = `${SERVICE.LOAN_APP}/api/v1/applications`;

// Common MIME → extension mapping (and reverse) for filling in gaps when the
// backend ends up with application/octet-stream or filenames lack an extension.
const MIME_EXT = {
  'application/pdf': 'pdf',
  'image/png': 'png',
  'image/jpeg': 'jpg',
  'image/jpg': 'jpg',
  'image/gif': 'gif',
  'image/webp': 'webp',
  'application/msword': 'doc',
  'application/vnd.openxmlformats-officedocument.wordprocessingml.document': 'docx',
  'application/vnd.ms-excel': 'xls',
  'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet': 'xlsx',
  'text/plain': 'txt',
  'text/csv': 'csv',
};

const EXT_MIME = {
  pdf: 'application/pdf',
  png: 'image/png',
  jpg: 'image/jpeg',
  jpeg: 'image/jpeg',
  gif: 'image/gif',
  webp: 'image/webp',
  doc: 'application/msword',
  docx: 'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
  xls: 'application/vnd.ms-excel',
  xlsx: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
  txt: 'text/plain',
  csv: 'text/csv',
};

// Lifts whatever signal is available - explicit contentType, a real extension
// on originalFileName, or the extension Spring kept on disk in fileUri - and
// produces { mime, ext }. application/octet-stream is treated as "no signal"
// because that's the placeholder the backend falls back to.
const resolveType = ({ contentType, originalFileName, fileUri } = {}) => {
  const fromCt =
    contentType && contentType.toLowerCase() !== 'application/octet-stream'
      ? contentType.toLowerCase()
      : null;
  const extFromName = (originalFileName || '').match(/\.([a-z0-9]{1,5})$/i)?.[1]?.toLowerCase();
  const extFromUri  = (fileUri          || '').match(/\.([a-z0-9]{1,5})(?:$|[?#])/i)?.[1]?.toLowerCase();
  const ext = extFromName || extFromUri || (fromCt && MIME_EXT[fromCt]) || '';
  const mime = fromCt || EXT_MIME[ext] || 'application/octet-stream';
  return { mime, ext };
};

// Reads the first 12 bytes of the blob and matches against known magic-byte
// signatures. This is the most reliable way to identify a file because it
// looks at the actual bytes, not metadata that may be wrong.
const sniffMimeFromBytes = async (blob) => {
  try {
    const slice = blob.slice(0, 12);
    const buf = new Uint8Array(await slice.arrayBuffer());
    const hex = Array.from(buf).map((b) => b.toString(16).padStart(2, '0')).join('');

    // %PDF
    if (hex.startsWith('25504446')) return { mime: 'application/pdf', ext: 'pdf' };
    // PNG
    if (hex.startsWith('89504e470d0a1a0a')) return { mime: 'image/png', ext: 'png' };
    // JPEG (FF D8 FF)
    if (hex.startsWith('ffd8ff')) return { mime: 'image/jpeg', ext: 'jpg' };
    // GIF87a / GIF89a
    if (hex.startsWith('474946383761') || hex.startsWith('474946383961'))
      return { mime: 'image/gif', ext: 'gif' };
    // WEBP: RIFF....WEBP - chars 16..24 hex
    if (hex.startsWith('52494646') && hex.slice(16, 24) === '57454250')
      return { mime: 'image/webp', ext: 'webp' };
    // ZIP container - DOCX / XLSX / PPTX (PK\x03\x04). We can't tell which
    // Office variant without parsing the archive, so default to DOCX which
    // is the most common case for loan-doc uploads.
    if (hex.startsWith('504b0304')) {
      return {
        mime: 'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
        ext: 'docx',
      };
    }
    // Old OLE2 - .doc / .xls / .ppt
    if (hex.startsWith('d0cf11e0a1b11ae1')) return { mime: 'application/msword', ext: 'doc' };
    return null;
  } catch {
    return null;
  }
};

export const applicationApi = {
  getAll: (params) => axiosClient.get(BASE, { params }),

  // Backend exposes filtering by status as a path variable (not a query param)
  // and expects the UPPERCASE enum name: DRAFT / SUBMITTED / UNDER_REVIEW / APPROVED / REJECTED.
  getByStatus: (status) =>
    axiosClient.get(`${BASE}/status/${String(status).toUpperCase()}`),

  getById: (id) => axiosClient.get(`${BASE}/${id}`),
  getByCustomer: (customerId) =>
    axiosClient.get(`${BASE}/customer/${customerId}`),
  create: (data) => axiosClient.post(BASE, data),
  update: (id, data) => axiosClient.put(`${BASE}/${id}`, data),

  // Backend: DELETE /api/v1/applications/{id}
  // Service layer enforces that only DRAFT applications can be deleted.
  // Customer can delete their own DRAFT app from My Applications.
  delete: (id) => axiosClient.delete(`${BASE}/${id}`),

  // Backend: PATCH /api/v1/applications/{id}/submit (not POST).
  // This same endpoint handles BOTH initial submission AND re-submission
  // after the approver returns an application for more info - the returned
  // app sits in DRAFT, the customer revises it, and the branch officer hits
  // submit again to push it back through the appraisal pipeline.
  submit: (id) => axiosClient.patch(`${BASE}/${id}/submit`),

  // Backend: POST /api/v1/applications/{id}/request-info
  // Branch officer asks the customer for more info before submitting (e.g.
  // missing salary slip, illegible address proof). Only valid on DRAFT
  // applications. The backend overwrites remarks with the reason and fires
  // a customer notification carrying the same text.
  requestMoreInfo: (id, reason) =>
    axiosClient.post(`${BASE}/${id}/request-info`, { reason }),

  // Backend: POST /api/v1/applications/{id}/ready-for-review
  // Customer's explicit confirmation that they've addressed the branch
  // officer's request for more info. Clears the awaitingCustomerResponse
  // flag so the application reappears in the branch officer's active queue.
  markReadyForReview: (id) =>
    axiosClient.post(`${BASE}/${id}/ready-for-review`),

  // Backend signature:
  //   POST /api/v1/applications/{id}/documents?documentType=<DocumentType>
  //   multipart body must contain a "file" part.
  // documentType is a QUERY param, not part of the multipart body.
  //
  // IMPORTANT: explicitly unset Content-Type. axiosClient sets a default of
  // 'application/json' on the instance, which leaks into multipart calls and
  // makes Tomcat reject the request with "Current request is not a multipart
  // request". By setting it to undefined here, axios + the browser will set
  // 'multipart/form-data; boundary=...' with the correct boundary token.
  uploadDocument: (id, formData, documentType) =>
    axiosClient.post(`${BASE}/${id}/documents`, formData, {
      headers: { 'Content-Type': undefined },
      params: { documentType },
    }),
  // silent: true - an application with no documents shouldn't pop an error toast.
  getDocuments: (id) =>
    axiosClient.get(`${BASE}/${id}/documents`, { silent: true }),

  // Backend expects DocumentVerificationRequest:
  //   { verificationStatus: 'VERIFIED'|'REJECTED', verificationRemarks?: string }
  verifyDocument: (applicationId, documentId, body) =>
    axiosClient.patch(
      `${BASE}/${applicationId}/documents/${documentId}/verify`,
      body
    ),
};

// Alias for components that import { documentApi } directly.
export const documentApi = {
  listForApplication: (applicationId) => applicationApi.getDocuments(applicationId),
  upload: (applicationId, file, documentType) => {
    const fd = new FormData();
    fd.append('file', file);
    return applicationApi.uploadDocument(applicationId, fd, documentType);
  },
  // payload should be { verificationStatus, verificationRemarks? }
  verify: (applicationId, documentId, payload) =>
    applicationApi.verifyDocument(applicationId, documentId, payload),
  delete: (applicationId, documentId) =>
    axiosClient.delete(`${BASE}/${applicationId}/documents/${documentId}`),
  // Streams the file with the JWT attached and returns { blob, mime, ext }.
  // Detection priority (most → least reliable):
  //   1. Magic bytes in the file itself (foolproof - looks at actual content)
  //   2. Metadata chain: contentType → originalFileName ext → fileUri ext
  //   3. Last resort: application/octet-stream
  // The returned blob is RE-TYPED with the detected MIME so <iframe>/<img>
  // render correctly even if the backend stored octet-stream.
  fetchBlob: async (applicationId, doc) => {
    const resp = await axiosClient.get(
      `${BASE}/${applicationId}/documents/${doc.documentId}/download`,
      { responseType: 'blob' }
    );
    const raw = resp instanceof Blob ? resp : new Blob([resp]);

    // Try magic-byte sniffing first - most reliable signal.
    const sniffed = await sniffMimeFromBytes(raw);
    // Fall back to metadata-derived resolution.
    const meta = resolveType(doc);
    const mime = sniffed?.mime || meta.mime;
    const ext = sniffed?.ext || meta.ext;

    const blob = new Blob([raw], { type: mime });
    return { blob, mime, ext };
  },

  // Triggers a browser download with the right filename + extension.
  download: async (applicationId, doc) => {
    const { blob, ext } = await documentApi.fetchBlob(applicationId, doc);
    // Build the name: keep the original if it has a real extension, otherwise
    // append the extension we detected (magic-byte > metadata).
    const base = (doc.originalFileName || `document-${doc.documentId}`)
      .replace(/[\\/:*?"<>|]/g, '_');
    const filename = /\.[a-z0-9]{1,5}$/i.test(base)
      ? base
      : ext
      ? `${base}.${ext}`
      : base;

    const url = window.URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    a.remove();
    window.URL.revokeObjectURL(url);
  },
};
