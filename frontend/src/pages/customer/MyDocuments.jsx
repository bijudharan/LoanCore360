import React, { useState, useEffect } from 'react';
import { useSearchParams } from 'react-router-dom';
import { FileText } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { applicationApi, documentApi } from '../../api/applicationApi';
import Loader from '../../components/common/Loader';
import Badge from '../../components/common/Badge';
import EmptyState from '../../components/common/EmptyState';
import Modal from '../../components/common/Modal';
import DocPreview from '../../components/common/DocPreview';
import { formatDateTime, formatCurrencyCompact } from '../../utils/helpers';
import { DOCUMENT_TYPES } from '../../utils/constants';
import { toast } from 'react-toastify';

// Customer-facing document upload page. The customer picks one of their own
// applications, then uploads supporting documents (KYC, income proof, etc.).
// Verification is still done by the branch officer.
const MyDocuments = () => {
  const { customerId } = useAuth();
  const [searchParams] = useSearchParams();
  const [applications, setApplications] = useState([]);
  const [applicationId, setApplicationId] = useState('');
  const [documents, setDocuments] = useState([]);
  const [loadingApps, setLoadingApps] = useState(true);
  const [loadingDocs, setLoadingDocs] = useState(false);
  const [docType, setDocType] = useState('');
  const [file, setFile] = useState(null);
  const [uploading, setUploading] = useState(false);

  // Inline preview state - same UX as the approver and branch officer pages.
  const [preview, setPreview] = useState(null); // { blobUrl, contentType, name }

  const openPreview = async (doc) => {
    try {
      const { blob, mime } = await documentApi.fetchBlob(applicationId, doc);
      const blobUrl = window.URL.createObjectURL(blob);
      setPreview({
        blobUrl,
        contentType: mime,
        name: doc.originalFileName || doc.fileName || `Document #${doc.documentId}`,
      });
    } catch {
      toast.error('Could not load document preview');
    }
  };

  const closePreview = () => {
    if (preview?.blobUrl) window.URL.revokeObjectURL(preview.blobUrl);
    setPreview(null);
  };

  useEffect(() => {
    const load = async () => {
      if (!customerId) {
        setLoadingApps(false);
        return;
      }
      try {
        const apps = await applicationApi.getByCustomer(customerId);
        const list = Array.isArray(apps) ? apps : (apps?.content || []);
        // Only DRAFT applications are mutable by the customer. Once an app is
        // SUBMITTED / UNDER_REVIEW / APPROVED / REJECTED, it's locked. If the
        // approver returns it for more info, the status flips back to DRAFT
        // and it reappears in this dropdown automatically.
        const drafts = list.filter((a) => a.status === 'DRAFT');
        setApplications(drafts);

        // Deep-link support: when the user clicks "Upload Docs" on My
        // Applications, we land here with ?applicationId=N. Pre-select the
        // dropdown and fetch its documents so the customer doesn't have to
        // hunt for their application again.
        const requestedId = searchParams.get('applicationId');
        if (requestedId && drafts.some((a) => String(a.applicationId) === requestedId)) {
          setApplicationId(requestedId);
          loadDocs(requestedId);
        }
      } catch {
        setApplications([]);
      } finally {
        setLoadingApps(false);
      }
    };
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [customerId]);

  const loadDocs = async (appId) => {
    if (!appId) return;
    setLoadingDocs(true);
    try {
      const data = await documentApi.listForApplication(appId);
      setDocuments(data || []);
    } catch {
      setDocuments([]);
    } finally {
      setLoadingDocs(false);
    }
  };

  const handleSelectApplication = (e) => {
    const id = e.target.value;
    setApplicationId(id);
    setDocuments([]);
    if (id) loadDocs(id);
  };

  const handleDelete = async (doc) => {
    const nice = doc.originalFileName || doc.fileName || `Document #${doc.documentId}`;
    if (!window.confirm(`Delete "${nice}"? You can re-upload if needed.`)) {
      return;
    }
    try {
      await documentApi.delete(applicationId, doc.documentId);
      toast.success('Document deleted');
      loadDocs(applicationId);
    } catch {
      // axios interceptor toasts the backend error (e.g. if the app is no
      // longer in DRAFT and the service rejected the delete)
    }
  };

  const handleUpload = async (e) => {
    e.preventDefault();
    if (!applicationId) {
      toast.error('Please select an application first');
      return;
    }
    if (!file || !docType) {
      toast.error('Select a document type and a file');
      return;
    }
    setUploading(true);
    try {
      await documentApi.upload(applicationId, file, docType);
      toast.success('Document uploaded. Branch officer will verify it shortly.');
      setFile(null);
      setDocType('');
      // Reset the file input element so the user can pick another file
      const fileInput = e.target.querySelector('input[type="file"]');
      if (fileInput) fileInput.value = '';
      loadDocs(applicationId);
    } catch {
      // toast handled by axios interceptor
    } finally {
      setUploading(false);
    }
  };

  if (loadingApps) return <Loader />;

  if (!customerId) {
    return (
      <EmptyState
        icon={<FileText size={28} strokeWidth={1.6} />}
        title="No customer profile"
        message="Please complete your profile from the dashboard before uploading documents."
      />
    );
  }

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">My Documents</h1>
          <p className="page-subtitle">
            Upload supporting documents for your loan application. Your branch
            officer will verify them.
          </p>
        </div>
      </div>

      <div className="card">
        <div className="form-group">
          <label className="form-label">Select Application</label>
          <select
            className="form-control"
            value={applicationId}
            onChange={handleSelectApplication}
          >
            <option value="">-- choose an application --</option>
            {applications.map((a) => (
              <option key={a.applicationId} value={a.applicationId}>
                #{a.applicationId} · {formatCurrencyCompact(a.requestedAmount)} · {a.status}
              </option>
            ))}
          </select>
          {applications.length === 0 && (
            <p className="text-muted mt-2">
              No editable applications. You can upload documents only on
              applications still in <strong>Draft</strong>. Apply for a loan
              first, or wait for the branch / approver to return an existing
              application if more info is needed.
            </p>
          )}
        </div>
      </div>

      {applicationId && (
        <div className="card">
          <h3 className="card-title">Upload New Document</h3>
          <form onSubmit={handleUpload}>
            <div className="form-row">
              <div className="form-group">
                <label className="form-label">Document Type *</label>
                <select
                  className="form-control"
                  value={docType}
                  onChange={(e) => setDocType(e.target.value)}
                  required
                >
                  <option value="">Select type</option>
                  {DOCUMENT_TYPES.map((t) => (
                    <option key={t} value={t}>{t.replace(/_/g, ' ')}</option>
                  ))}
                </select>
              </div>
              <div className="form-group">
                <label className="form-label">File *</label>
                <input
                  type="file"
                  className="form-control"
                  onChange={(e) => setFile(e.target.files[0])}
                  required
                />
              </div>
            </div>
            <button type="submit" className="btn btn-primary" disabled={uploading}>
              {uploading ? 'Uploading...' : 'Upload'}
            </button>
          </form>
        </div>
      )}

      {applicationId && (
        loadingDocs ? (
          <Loader />
        ) : documents.length === 0 ? (
          <EmptyState title="No documents uploaded yet" />
        ) : (
          <div className="card">
            <h3 className="card-title">My Uploaded Documents</h3>
            <div className="table-container">
              <table className="table">
                <thead>
                  <tr>
                    <th>Doc ID</th>
                    <th>Type</th>
                    <th>File</th>
                    <th>Uploaded</th>
                    <th>Status</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {documents.map((d) => (
                    // Whole-row click opens the inline preview. The Actions
                    // cell stops propagation so Download / Delete don't also
                    // trigger it. Identical UX to approver + branch officer.
                    <tr
                      key={d.documentId}
                      onClick={() => openPreview(d)}
                      style={{ cursor: 'pointer' }}
                      title="Click to preview this document"
                    >
                      <td>#{d.documentId}</td>
                      <td>{d.documentType}</td>
                      <td>{d.originalFileName || d.fileName || '-'}</td>
                      <td>{formatDateTime(d.uploadDate || d.uploadedDate)}</td>
                      <td><Badge status={d.verificationStatus} /></td>
                      <td
                        onClick={(e) => e.stopPropagation()}
                        style={{ whiteSpace: 'nowrap' }}
                      >
                        <div style={{ display: 'inline-flex', gap: 6 }}>
                          <button
                            className="btn btn-outline btn-sm"
                            onClick={() => documentApi.download(applicationId, d)}
                          >
                            Download
                          </button>
                          <button
                            className="btn btn-danger btn-sm"
                            onClick={() => handleDelete(d)}
                            title="Remove this document. You can upload a replacement."
                          >
                            Delete
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        )
      )}

      <Modal
        isOpen={!!preview}
        onClose={closePreview}
        title={preview?.name || 'Document Preview'}
        size="lg"
      >
        {preview && (
          <DocPreview
            blobUrl={preview.blobUrl}
            contentType={preview.contentType}
            name={preview.name}
          />
        )}
      </Modal>
    </div>
  );
};

export default MyDocuments;
