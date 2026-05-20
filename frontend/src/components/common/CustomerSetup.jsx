import React, { useState } from 'react';
import { useAuth } from '../../context/AuthContext';
import { customerApi } from '../../api/customerApi';
import { CUSTOMER_SEGMENT, KYC_STATUS } from '../../utils/constants';
import { toast } from 'react-toastify';

const CustomerSetup = ({ onComplete }) => {
  const { user, setCustomerId, tryResolveCustomerId } = useAuth();
  const [submitting, setSubmitting] = useState(false);
  const [formData, setFormData] = useState({
    name: '',
    dob: '',
    contactInfo: user?.username || '',
    segment: CUSTOMER_SEGMENT.RETAIL,
    kycStatus: KYC_STATUS.PENDING,
  });

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      // First try to resolve again - they may have been created elsewhere
      const existing = await tryResolveCustomerId(formData.contactInfo);
      if (existing) {
        toast.success('Customer profile linked');
        onComplete?.();
        return;
      }
      // Include userId so the customer record is linked to the logged-in user
      const payload = { ...formData, userId: user?.userId };
      const created = await customerApi.create(payload);

      // Try every possible shape: unwrapped record, axios envelope, or raw id.
      const newId =
        created?.customerId ||
        created?.data?.customerId ||
        created?.id;

      if (newId) {
        setCustomerId(newId);
        toast.success('Customer profile created');
        onComplete?.();
        return;
      }

      // Fallback - if the create response didn't include an id (unexpected
      // backend shape), re-resolve from the list so we don't leave the user
      // stuck on the form.
      const resolved = await tryResolveCustomerId(formData.contactInfo);
      if (resolved) {
        toast.success('Customer profile created');
        onComplete?.();
      } else {
        toast.error('Profile saved, but we could not retrieve the new customer id. Please refresh.');
      }
    } catch (err) {
      console.error('Save Profile failed:', err);
      // Global axios interceptor already shows a toast; no need to duplicate.
    } finally {
      setSubmitting(false);
    }
  };

  const change = (e) =>
    setFormData({ ...formData, [e.target.name]: e.target.value });

  return (
    <div className="card" style={{ maxWidth: 720 }}>
      <h3 className="card-title">Set up your customer profile</h3>
      <p className="text-muted mb-4">
        We need a few details to link your account to a customer record before you can apply for a loan.
      </p>
      <form onSubmit={handleSubmit}>
        <div className="form-row">
          <div className="form-group">
            <label className="form-label">Full Name *</label>
            <input
              name="name"
              type="text"
              className="form-control"
              value={formData.name}
              onChange={change}
              required
            />
          </div>
          <div className="form-group">
            <label className="form-label">Date of Birth *</label>
            <input
              name="dob"
              type="date"
              className="form-control"
              value={formData.dob}
              onChange={change}
              required
            />
          </div>
        </div>
        <div className="form-row">
          <div className="form-group">
            <label className="form-label">Contact Info (email or phone) *</label>
            <input
              name="contactInfo"
              type="text"
              className="form-control"
              value={formData.contactInfo}
              onChange={change}
              required
            />
          </div>
          <div className="form-group">
            <label className="form-label">Segment *</label>
            <select
              name="segment"
              className="form-control"
              value={formData.segment}
              onChange={change}
            >
              <option value={CUSTOMER_SEGMENT.RETAIL}>Retail</option>
              <option value={CUSTOMER_SEGMENT.CORPORATE}>Corporate</option>
            </select>
          </div>
        </div>
        <button type="submit" className="btn btn-primary" disabled={submitting}>
          {submitting ? 'Saving...' : 'Save Profile'}
        </button>
      </form>
    </div>
  );
};

export default CustomerSetup;
