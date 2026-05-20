import React, { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import { productApi } from '../../api/productApi';
import { applicationApi } from '../../api/applicationApi';
import { calculateEMI, formatCurrency } from '../../utils/helpers';
import {
  PRODUCT_CATEGORY_LABEL,
  INTEREST_METHOD_LABEL,
} from '../../utils/constants';
import { toast } from 'react-toastify';

const ApplyLoan = () => {
  const navigate = useNavigate();
  const { customerId: ctxCustomerId } = useAuth();
  const [products, setProducts] = useState([]);
  const [formData, setFormData] = useState({
    productId: '',
    requestedAmount: '',
    tenureMonths: '',
    purpose: '',
  });
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    const fetchProducts = async () => {
      try {
        // Backend returns a Spring Data Page object: { content, totalElements, ... }
        // (or, on older endpoints, a plain array). Handle both.
        const data = await productApi.getAll();
        const list = Array.isArray(data) ? data : (data?.content || []);
        // Status enum values are uppercase on the backend (ACTIVE/INACTIVE/RETIRED).
        // Some endpoints return them already filtered; we filter again just in case.
        setProducts(list.filter((p) => !p.status || p.status === 'ACTIVE'));
      } catch {
        // handled by axios interceptor
      }
    };
    fetchProducts();
  }, []);

  const selectedProduct = products.find(
    (p) => p.productId === parseInt(formData.productId)
  );

  const estimatedEMI =
    selectedProduct && formData.requestedAmount && formData.tenureMonths
      ? calculateEMI(
          parseFloat(formData.requestedAmount),
          selectedProduct.interestRate || 10,
          parseInt(formData.tenureMonths)
        )
      : 0;

  const handleChange = (e) => {
    setFormData({ ...formData, [e.target.name]: e.target.value });
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      // Use the customerId resolved at login / saved via CustomerSetup.
      const customerId = ctxCustomerId;
      if (!customerId) {
        toast.error('No customer profile found. Please complete your profile first.');
        setSubmitting(false);
        return;
      }

      // Backend LoanApplicationRequest is a Java record - only these fields are accepted:
      //   { customerId, productId, requestedAmount, tenureMonths, remarks }
      // 'purpose' from the form maps to 'remarks'.
      await applicationApi.create({
        customerId,
        productId: parseInt(formData.productId),
        requestedAmount: parseFloat(formData.requestedAmount),
        tenureMonths: parseInt(formData.tenureMonths),
        remarks: formData.purpose,
      });
      toast.success(
        'Draft saved. A branch officer will reach out to collect documents ' +
        'and formally submit your application.'
      );
      navigate('/customer/applications');
    } catch {
      // handled by axios interceptor
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Apply for a Loan</h1>
          <p className="page-subtitle">
            Tell us what you need. A branch officer will then contact you to
            collect KYC documents and finalize your application.
          </p>
        </div>
      </div>

      <div className="card">
        <form onSubmit={handleSubmit}>
          <div className="form-group">
            <label className="form-label">Loan Product *</label>
            <select
              name="productId"
              className="form-control"
              value={formData.productId}
              onChange={handleChange}
              required
            >
              <option value="">Select a loan product</option>
              {products.map((p) => (
                <option key={p.productId} value={p.productId}>
                  {p.name} ({PRODUCT_CATEGORY_LABEL[p.category] || p.category}) - {formatCurrency(p.minAmount)} to {formatCurrency(p.maxAmount)}
                </option>
              ))}
            </select>
          </div>

          {selectedProduct && (
            <div
              style={{
                background: '#eff6ff',
                padding: 16,
                borderRadius: 8,
                marginBottom: 16,
                fontSize: 14,
              }}
            >
              <strong>Product Details:</strong>
              <div style={{ marginTop: 8 }}>
                Interest Method: <strong>{INTEREST_METHOD_LABEL[selectedProduct.interestMethod] || selectedProduct.interestMethod}</strong> |{' '}
                Tenure: <strong>{selectedProduct.minTenure} - {selectedProduct.maxTenure} months</strong>
              </div>
            </div>
          )}

          <div className="form-row">
            <div className="form-group">
              <label className="form-label">Requested Amount (₹) *</label>
              <input
                type="number"
                name="requestedAmount"
                className="form-control"
                value={formData.requestedAmount}
                onChange={handleChange}
                min={selectedProduct?.minAmount}
                max={selectedProduct?.maxAmount}
                required
              />
            </div>
            <div className="form-group">
              <label className="form-label">Tenure (Months) *</label>
              <input
                type="number"
                name="tenureMonths"
                className="form-control"
                value={formData.tenureMonths}
                onChange={handleChange}
                min={selectedProduct?.minTenure}
                max={selectedProduct?.maxTenure}
                required
              />
            </div>
          </div>

          <div className="form-group">
            <label className="form-label">Purpose</label>
            <textarea
              name="purpose"
              className="form-control"
              rows="3"
              value={formData.purpose}
              onChange={handleChange}
              placeholder="Describe the purpose of the loan..."
            />
          </div>

          {estimatedEMI > 0 && (
            <div
              style={{
                background: '#f0fdf4',
                padding: 16,
                borderRadius: 8,
                marginBottom: 16,
                border: '1px solid #86efac',
              }}
            >
              <div className="text-muted" style={{ fontSize: 13 }}>Estimated EMI</div>
              <div style={{ fontSize: 24, fontWeight: 700, color: '#166534' }}>
                {formatCurrency(estimatedEMI)} / month
              </div>
              <small className="text-muted">
                * Final EMI may vary based on actual interest rate and approval
              </small>
            </div>
          )}

          <div className="flex gap-2">
            <button type="submit" className="btn btn-primary" disabled={submitting}>
              {submitting ? 'Saving...' : 'Save Draft Application'}
            </button>
            <button
              type="button"
              className="btn btn-outline"
              onClick={() => navigate('/customer/dashboard')}
            >
              Cancel
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};

export default ApplyLoan;
