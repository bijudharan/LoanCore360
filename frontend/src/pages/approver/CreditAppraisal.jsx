import React, { useEffect, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { Check, X, Undo2 } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { applicationApi, documentApi } from '../../api/applicationApi';
import { approvalApi } from '../../api/approvalApi';
import { productApi } from '../../api/productApi';
import Loader from '../../components/common/Loader';
import Badge from '../../components/common/Badge';
import Modal from '../../components/common/Modal';
import DocPreview from '../../components/common/DocPreview';
import { formatCurrency, formatDate } from '../../utils/helpers';
import { PRODUCT_CATEGORY_LABEL } from '../../utils/constants';
import { toast } from 'react-toastify';

const CreditAppraisal = () => {
  const navigate = useNavigate();
  const { user } = useAuth();
  const [params] = useSearchParams();
  const appId = params.get('id');
  const [application, setApplication] = useState(null);
  const [product, setProduct] = useState(null);
  const [documents, setDocuments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [appraisal, setAppraisal] = useState({
    score: '',
    remarks: '',
    riskLevel: null, // LOW / MEDIUM / HIGH - computed by backend from score
  });
  const [decision, setDecision] = useState({
    notes: '',
    sanctionedAmount: '',
    interestRate: '',
  });

  // True once the approver has saved their appraisal. We use it to lock the form
  // afterwards (no PUT endpoint on the backend, so editing post-save isn't supported).
  // Also true if a real appraisal already exists on page load (e.g. the approver
  // saved it earlier and came back).
  const [appraisalExists, setAppraisalExists] = useState(false);

  // Document preview state. blobUrl is an in-memory object URL we render into
  // an <iframe>/<img>. We revoke it on close to release memory.
  const [preview, setPreview] = useState(null); // { blobUrl, contentType, name }

  const openPreview = async (doc) => {
    try {
      const { blob, mime } = await documentApi.fetchBlob(appId, doc);
      const blobUrl = window.URL.createObjectURL(blob);
      setPreview({
        blobUrl,
        // mime is resolved from contentType → originalFileName → fileUri,
        // so it tells the modal whether to use <iframe>, <img>, or fallback.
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
    if (!appId) return;
    const fetch = async () => {
      try {
        // 1. Application + documents from loan-app-mngmt-service.
        const [app, docs] = await Promise.all([
          applicationApi.getById(appId),
          applicationApi.getDocuments(appId).catch(() => []),
        ]);
        setApplication(app);
        setDocuments(Array.isArray(docs) ? docs : (docs?.content || []));
        if (app) {
          setDecision({
            notes: '',
            sanctionedAmount: app.requestedAmount?.toString() || '',
            interestRate: '10',
          });
          // 2. Fetch product + the currently-active interest rule for that product.
          //    The rate is determined by product config, not by the approver - locking
          //    it here prevents anyone from typing an arbitrary number that downstream
          //    services would then trust.
          if (app.productId) {
            try {
              const p = await productApi.getById(app.productId);
              setProduct(p);
            } catch {
              // non-fatal - UI will fall back to showing the productId
            }
            try {
              // Use the dedicated /current endpoint - the backend already
              // knows which rule is effective TODAY (between effectiveFrom and
              // effectiveTo). Picking client-side via `!effectiveTo` was wrong
              // because it picks the FIRST open-ended rule, which may be the
              // oldest or a future-dated one, not the currently effective one.
              const current = await productApi.getCurrentInterestRule(app.productId);
              if (current?.rate != null) {
                setDecision((d) => ({ ...d, interestRate: String(current.rate) }));
              }
            } catch {
              // 404 = no current rule on file - leave the default 10% in place
              // so the approver still sees something rather than a blank.
            }
          }
        }
        // 3. Check if a REAL appraisal already exists (i.e. approver has saved one).
        //    If found, pre-fill + lock the form so the approver doesn't try to re-save.
        //    For a fresh review the score input stays blank - the approver looks it
        //    up on CIBIL via the PAN (see the in-page banner) and types it in.
        try {
          const existingAppraisal = await approvalApi.getAppraisal(appId);
          if (existingAppraisal && existingAppraisal.appraisalId) {
            setAppraisal({
              score: String(existingAppraisal.score ?? ''),
              remarks: existingAppraisal.remarks || '',
              riskLevel: existingAppraisal.riskLevel || null,
            });
            setAppraisalExists(true);
          }
        } catch {
          // 404 = no appraisal yet, which is the normal case for a fresh review
        }
      } catch {
        // handled by axios interceptor
      } finally {
        setLoading(false);
      }
    };
    fetch();
  }, [appId]);

  const submitAppraisal = async () => {
    if (!appraisal.score) {
      toast.error('Enter credit score');
      return;
    }
    if (!user?.userId) {
      toast.error('Could not determine approver identity. Please log out and log in again.');
      return;
    }
    setSubmitting(true);
    try {
      const saved = await approvalApi.createAppraisal(appId, user.userId, {
        score: parseInt(appraisal.score, 10),
        remarks: appraisal.remarks,
      });
      toast.success('Appraisal saved');
      // Backend response carries riskLevel computed from the score band.
      // Persist it in component state so the badge + hints render immediately.
      setAppraisal((a) => ({ ...a, riskLevel: saved?.riskLevel || null }));
      setAppraisalExists(true);
    } catch {
      // handled by axios interceptor
    } finally {
      setSubmitting(false);
    }
  };

  // Visual styling for the risk badge - mirrors typical traffic-light convention.
  const riskStyles = {
    LOW:    { background: '#dcfce7', color: '#166534', border: '1px solid #86efac' },
    MEDIUM: { background: '#fef9c3', color: '#854d0e', border: '1px solid #fde047' },
    HIGH:   { background: '#fee2e2', color: '#991b1b', border: '1px solid #fca5a5' },
  };

  // Suggested max sanctioned amount as a fraction of the requested amount.
  // The approver isn't bound by this - it's just a guardrail.
  const sanctionCapPct = { LOW: 1.0, MEDIUM: 0.7, HIGH: 0.3 };
  const recommendedCap =
    appraisal.riskLevel && application?.requestedAmount
      ? Math.round(application.requestedAmount * sanctionCapPct[appraisal.riskLevel])
      : null;

  const handleDecision = async (action) => {
    if (!user?.userId) {
      toast.error('Could not determine approver identity. Please log out and log in again.');
      return;
    }
    setSubmitting(true);
    try {
      // Backend ApprovalStage only consumes: applicationId, approverId, stageName,
      // decision, notes. sanctionedAmount and interestRate aren't stored at the
      // ApprovalStage level - they belong with the loan account when the operations
      // team disburses. We keep them visible here for the approver's reference only.
      const payload = { notes: decision.notes };
      if (action === 'approve') {
        await approvalApi.approve(appId, user.userId, payload);
      } else if (action === 'reject') {
        await approvalApi.reject(appId, user.userId, payload);
      } else {
        await approvalApi.return(appId, user.userId, payload);
      }
      toast.success(`Application ${action}d successfully`);
      navigate('/approver/pending');
    } catch {
      // handled
    } finally {
      setSubmitting(false);
    }
  };

  if (!appId) {
    return (
      <div>
        <h1 className="page-title">Credit Appraisal</h1>
        <p className="text-muted mt-4">
          Select an application from the Pending Approvals list to review.
        </p>
      </div>
    );
  }

  if (loading) return <Loader />;
  if (!application) return <p>Application not found.</p>;

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Credit Appraisal - #{application.applicationId}</h1>
          <p className="page-subtitle">Review and decide on this application</p>
        </div>
        <Badge status={application.status} />
      </div>

      <div className="card">
        <h3 className="card-title">Application Details</h3>
        <div className="form-row">
          <div>
            <p className="text-muted" style={{ fontSize: 12 }}>Customer</p>
            <p><strong>{application.customerName || '-'}</strong></p>
          </div>
          <div>
            <p className="text-muted" style={{ fontSize: 12 }}>Product</p>
            <p>
              <strong>
                {product?.name || `Product #${application.productId}`}
              </strong>
              {product?.category && (
                <span className="text-muted" style={{ marginLeft: 6, fontSize: 13 }}>
                  ({PRODUCT_CATEGORY_LABEL[product.category] || product.category})
                </span>
              )}
            </p>
          </div>
          <div>
            <p className="text-muted" style={{ fontSize: 12 }}>Requested Amount</p>
            <p><strong>{formatCurrency(application.requestedAmount)}</strong></p>
          </div>
          <div>
            <p className="text-muted" style={{ fontSize: 12 }}>Tenure</p>
            <p><strong>{application.tenureMonths} months</strong></p>
          </div>
          <div>
            <p className="text-muted" style={{ fontSize: 12 }}>Applied On</p>
            <p><strong>{formatDate(application.applicationDate)}</strong></p>
          </div>
        </div>
      </div>

      <div className="card">
        <h3 className="card-title">Documents ({documents.length})</h3>
        {documents.length === 0 ? (
          <p className="text-muted">No documents uploaded</p>
        ) : (
          <div className="table-container">
            <table className="table">
              <thead>
                <tr>
                  <th>Type</th>
                  <th>File</th>
                  <th>Uploaded</th>
                  <th>Status</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                {documents.map((d) => (
                  // Click anywhere on the row (except inside the Action cell)
                  // to open the preview. The Action <td> stops propagation so
                  // the Download button doesn't double-trigger.
                  <tr
                    key={d.documentId}
                    onClick={() => openPreview(d)}
                    style={{ cursor: 'pointer' }}
                    title="Click to preview this document"
                  >
                    <td>{d.documentType}</td>
                    <td>{d.originalFileName || d.fileName || `Document #${d.documentId}`}</td>
                    <td>{formatDate(d.uploadedDate)}</td>
                    <td><Badge status={d.verificationStatus} /></td>
                    <td onClick={(e) => e.stopPropagation()}>
                      <button
                        className="btn btn-outline btn-sm"
                        onClick={() => documentApi.download(appId, d)}
                      >
                        Download
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      <div className="card">
        <h3 className="card-title">Credit Appraisal</h3>
        {appraisalExists && (
          <div
            style={{
              background: '#f0fdf4',
              border: '1px solid #86efac',
              padding: 12,
              borderRadius: 6,
              marginBottom: 12,
              fontSize: 13,
            }}
          >
            Appraisal saved. Proceed to the decision below.
          </div>
        )}
        {!appraisalExists && (() => {
          // Surface the IDENTITY_PROOF (PAN) so the approver can pull up
          // the customer's CIBIL score externally before entering it here.
          const identity = documents.find(
            (d) => d.documentType === 'IDENTITY_PROOF'
          );
          const verified = identity?.verificationStatus === 'VERIFIED';
          return (
            <div
              style={{
                background: verified ? '#eff6ff' : '#fef3c7',
                border: `1px solid ${verified ? '#93c5fd' : '#fde68a'}`,
                padding: 12,
                borderRadius: 6,
                marginBottom: 12,
                fontSize: 13,
              }}
            >
              <strong>How to enter the score:</strong> Look up this customer on
              the CIBIL portal using the PAN on file
              {identity ? (
                <> (Identity Proof:{' '}
                  <strong>{identity.fileName || `Doc #${identity.documentId}`}</strong>,
                  status{' '}
                  <strong>{identity.verificationStatus}</strong>)
                </>
              ) : (
                <>: <strong>no IDENTITY_PROOF document uploaded yet</strong>;
                  ask the customer / branch officer to upload PAN before scoring.
                </>
              )}
              . Type the score returned by the bureau into the box below.
            </div>
          );
        })()}
        {appraisal.riskLevel && (
          <div
            style={{
              ...riskStyles[appraisal.riskLevel],
              padding: '10px 14px',
              borderRadius: 6,
              marginBottom: 12,
              display: 'flex',
              alignItems: 'center',
              gap: 12,
              fontSize: 13,
            }}
          >
            <strong style={{ fontSize: 14 }}>
              Risk: {appraisal.riskLevel}
            </strong>
          </div>
        )}
        <div className="form-row">
          <div className="form-group">
            <label className="form-label">Credit Score (0-1000)</label>
            <input
              type="number"
              className="form-control"
              value={appraisal.score}
              onChange={(e) => setAppraisal({ ...appraisal, score: e.target.value })}
              min="0"
              max="1000"
              disabled={appraisalExists}
            />
            <small className="text-muted" style={{ fontSize: 12 }}>
              ≥ 750 LOW · 500-749 MEDIUM · &lt; 500 HIGH
            </small>
          </div>
          <div className="form-group">
            <label className="form-label">Remarks</label>
            <input
              type="text"
              className="form-control"
              value={appraisal.remarks}
              onChange={(e) => setAppraisal({ ...appraisal, remarks: e.target.value })}
              disabled={appraisalExists}
            />
          </div>
        </div>
        <button
          className="btn btn-outline"
          onClick={submitAppraisal}
          disabled={submitting || appraisalExists}
          title={appraisalExists ? 'Appraisal already on file' : 'Save the appraisal'}
        >
          {appraisalExists ? 'Appraisal Saved' : 'Save Appraisal'}
        </button>
      </div>

      <div className="card">
        <h3 className="card-title">Decision</h3>
        <div className="form-row">
          <div className="form-group">
            <label className="form-label">Sanctioned Amount</label>
            <input
              type="number"
              className="form-control"
              value={decision.sanctionedAmount}
              onChange={(e) =>
                setDecision({ ...decision, sanctionedAmount: e.target.value })
              }
            />
            {recommendedCap != null && (
              <small className="text-muted" style={{ fontSize: 12 }}>
                Risk-based suggested cap for {appraisal.riskLevel}: ≤
                {' '}{formatCurrency(recommendedCap)}
                {' '}({Math.round(sanctionCapPct[appraisal.riskLevel] * 100)}% of requested)
              </small>
            )}
          </div>
          <div className="form-group">
            <label className="form-label">Interest Rate (%)</label>
            <input
              type="number"
              step="0.01"
              className="form-control"
              value={decision.interestRate}
              readOnly
              disabled
              title="Rate is set by the product configuration"
              style={{ background: '#f3f4f6', cursor: 'not-allowed' }}
            />
            <small className="text-muted" style={{ fontSize: 12 }}>
              From product configuration (not editable here)
            </small>
          </div>
        </div>
        <div className="form-group">
          <label className="form-label">Decision Notes</label>
          <textarea
            className="form-control"
            rows="3"
            value={decision.notes}
            onChange={(e) => setDecision({ ...decision, notes: e.target.value })}
          />
        </div>
        <div className="flex gap-2">
          <button
            className="btn btn-success"
            onClick={() => handleDecision('approve')}
            disabled={submitting}
            style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}
          >
            <Check size={16} strokeWidth={2.2} /> Approve
          </button>
          <button
            className="btn btn-danger"
            onClick={() => handleDecision('reject')}
            disabled={submitting}
            style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}
          >
            <X size={16} strokeWidth={2.2} /> Reject
          </button>
          <button
            className="btn btn-warning"
            onClick={() => handleDecision('return')}
            disabled={submitting}
            style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}
          >
            <Undo2 size={16} strokeWidth={2} /> Return for More Info
          </button>
        </div>
      </div>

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

export default CreditAppraisal;
