import React, { useState } from 'react';
import { FileText } from 'lucide-react';
import { documentApi } from '../../api/applicationApi';
import Loader from '../../components/common/Loader';
import Badge from '../../components/common/Badge';
import EmptyState from '../../components/common/EmptyState';
import Modal from '../../components/common/Modal';
import DocPreview from '../../components/common/DocPreview';
import { formatDateTime } from '../../utils/helpers';
import { toast } from 'react-toastify';

// Branch officer review page. Customers upload their own documents from
// the customer-side "My Documents" page; the branch officer's job here is
// strictly to review and verify (or reject) what the customer submitted.
const Documents = () => {
  const [applicationId, setApplicationId] = useState('');
  const [documents, setDocuments] = useState([]);
  const [loading, setLoading] = useState(false);
  const [verifyRemarks, setVerifyRemarks] = useState('');

  // Inline preview state - same UX as the approver page so the officer can
  // glance at the document without leaving the page or going to Downloads.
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

  const loadDocs = async () => {
    if (!applicationId) {
      toast.error('Enter an application ID');
      return;
    }
    setLoading(true);
    try {
      const data = await documentApi.listForApplication(applicationId);
      setDocuments(data || []);
    } catch {
      setDocuments([]);
    } finally {
      setLoading(false);
    }
  };

  const handleVerify = async (docId, verificationStatus) => {
    try {
      await documentApi.verify(applicationId, docId, {
        verificationStatus,
        verificationRemarks: verifyRemarks || `${verificationStatus} by branch officer`,
      });
      toast.success(`Document ${verificationStatus}`);
      setVerifyRemarks('');
      loadDocs();
    } catch {
      // handled
    }
  };

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Document Review</h1>
          <p className="page-subtitle">
            Verify or reject documents that customers have uploaded for their loan applications.
          </p>
        </div>
      </div>

      <div className="card">
        <div className="form-row">
          <div className="form-group">
            <label className="form-label">Application ID</label>
            <input
              type="number"
              className="form-control"
              value={applicationId}
              onChange={(e) => setApplicationId(e.target.value)}
              placeholder="Enter application ID"
            />
          </div>
          <div className="form-group" style={{ display: 'flex', alignItems: 'flex-end' }}>
            <button className="btn btn-primary" onClick={loadDocs}>
              Load Documents
            </button>
          </div>
        </div>
      </div>

      {loading ? (
        <Loader />
      ) : (
        documents.length > 0 && (
          <div className="card">
            <h3 className="card-title">Customer-Uploaded Documents</h3>
            <div className="form-group">
              <label className="form-label">Verify / Reject Remarks (optional)</label>
              <input
                type="text"
                className="form-control"
                value={verifyRemarks}
                onChange={(e) => setVerifyRemarks(e.target.value)}
                placeholder='e.g. "Photo blurred, please re-upload"'
              />
            </div>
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
                  {documents.map((d) => {
                    // Clicking a row (anywhere except the Actions cell) opens
                    // the preview modal. The Actions <td> calls stopPropagation
                    // so Download/Verify/Reject buttons don't also trigger it.
                    const rowStyle = {
                      cursor: 'pointer',
                    };
                    return (
                      <tr
                        key={d.documentId}
                        onClick={() => openPreview(d)}
                        style={rowStyle}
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
                            {d.verificationStatus !== 'VERIFIED' && (
                              <>
                                <button
                                  className="btn btn-success btn-sm"
                                  onClick={() => handleVerify(d.documentId, 'VERIFIED')}
                                >
                                  Verify
                                </button>
                                <button
                                  className="btn btn-danger btn-sm"
                                  onClick={() => handleVerify(d.documentId, 'REJECTED')}
                                >
                                  Reject
                                </button>
                              </>
                            )}
                          </div>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          </div>
        )
      )}

      {!loading && applicationId && documents.length === 0 && (
        <EmptyState
          icon={<FileText size={28} strokeWidth={1.6} />}
          title="No documents found"
          message="The customer hasn't uploaded any documents for this application yet."
        />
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

export default Documents;
