import React, { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { customerApi } from '../../api/customerApi';
import { productApi, interestRuleApi } from '../../api/productApi';
import { applicationApi } from '../../api/applicationApi';
import { calculateEMI, formatCurrency } from '../../utils/helpers';
import { PRODUCT_STATUS, PRODUCT_CATEGORY_LABEL } from '../../utils/constants';
import { toast } from 'react-toastify';

const NewApplication = () => {
  const navigate = useNavigate();
  const [customers, setCustomers] = useState([]);
  const [products, setProducts] = useState([]);
  const [currentRate, setCurrentRate] = useState(null);
  const [formData, setFormData] = useState({
    customerId: '',
    productId: '',
    requestedAmount: '',
    tenureMonths: '',
    remarks: '',
  });
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    const fetch = async () => {
      try {
        const [customersResp, productsResp] = await Promise.all([
          customerApi.getAll().catch(() => []),
          productApi.getByStatus(PRODUCT_STATUS.ACTIVE).catch(() => []),
        ]);
        setCustomers(customersResp || []);
        const list = Array.isArray(productsResp) ? productsResp : productsResp?.content || [];
        setProducts(list);
      } catch {
        // handled
      }
    };
    fetch();
  }, []);

  const selectedProduct = products.find(
    (p) => Number(p.productId) === Number(formData.productId)
  );

  useEffect(() => {
    const loadRate = async () => {
      if (!formData.productId) {
        setCurrentRate(null);
        return;
      }
      try {
        // Backend InterestRuleResponse uses `rate` (BigDecimal), not
        // `interestRate`. Reading the wrong key silently produced null and
        // suppressed the rate hint in the form.
        const rule = await interestRuleApi.current(formData.productId);
        setCurrentRate(rule?.rate ?? null);
      } catch {
        setCurrentRate(null);
      }
    };
    loadRate();
  }, [formData.productId]);

  const estimatedEMI =
    selectedProduct && formData.requestedAmount && formData.tenureMonths && currentRate
      ? calculateEMI(
          parseFloat(formData.requestedAmount),
          parseFloat(currentRate),
          parseInt(formData.tenureMonths, 10)
        )
      : 0;

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      await applicationApi.create({
        customerId: parseInt(formData.customerId, 10),
        productId: parseInt(formData.productId, 10),
        requestedAmount: parseFloat(formData.requestedAmount),
        tenureMonths: parseInt(formData.tenureMonths, 10),
        remarks: formData.remarks,
      });
      toast.success('Application created successfully (Draft)');
      navigate('/branch/applications');
    } catch {
      // handled
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div>
      <div className="page-header">
        <h1 className="page-title">New Loan Application</h1>
      </div>

      <div className="card">
        <form onSubmit={handleSubmit}>
          <div className="form-row">
            <div className="form-group">
              <label className="form-label">Customer *</label>
              <select
                className="form-control"
                value={formData.customerId}
                onChange={(e) => setFormData({ ...formData, customerId: e.target.value })}
                required
              >
                <option value="">Select a customer</option>
                {customers.map((c) => (
                  <option key={c.customerId} value={c.customerId}>
                    #{c.customerId} · {c.name} ({c.contactInfo})
                  </option>
                ))}
              </select>
            </div>
            <div className="form-group">
              <label className="form-label">Loan Product *</label>
              <select
                className="form-control"
                value={formData.productId}
                onChange={(e) => setFormData({ ...formData, productId: e.target.value })}
                required
              >
                <option value="">Select product</option>
                {products.map((p) => (
                  <option key={p.productId} value={p.productId}>
                    {p.name} ({PRODUCT_CATEGORY_LABEL[p.category] || p.category})
                  </option>
                ))}
              </select>
              {currentRate != null && (
                <small className="text-muted">Current Rate: {currentRate}% p.a.</small>
              )}
            </div>
          </div>

          <div className="form-row">
            <div className="form-group">
              <label className="form-label">Requested Amount (₹) *</label>
              <input
                type="number"
                className="form-control"
                value={formData.requestedAmount}
                onChange={(e) => setFormData({ ...formData, requestedAmount: e.target.value })}
                min={selectedProduct?.minAmount || 1000}
                max={selectedProduct?.maxAmount}
                required
              />
              {selectedProduct && (
                <small className="text-muted">
                  Range: {formatCurrency(selectedProduct.minAmount)} - {formatCurrency(selectedProduct.maxAmount)}
                </small>
              )}
            </div>
            <div className="form-group">
              <label className="form-label">Tenure (Months) *</label>
              <input
                type="number"
                className="form-control"
                value={formData.tenureMonths}
                onChange={(e) => setFormData({ ...formData, tenureMonths: e.target.value })}
                min={selectedProduct?.minTenure || 1}
                max={selectedProduct?.maxTenure || 360}
                required
              />
              {selectedProduct && (
                <small className="text-muted">
                  Range: {selectedProduct.minTenure} - {selectedProduct.maxTenure} months
                </small>
              )}
            </div>
          </div>

          <div className="form-group">
            <label className="form-label">Remarks</label>
            <textarea
              className="form-control"
              rows="3"
              value={formData.remarks}
              onChange={(e) => setFormData({ ...formData, remarks: e.target.value })}
            />
          </div>

          {estimatedEMI > 0 && (
            <div style={{ background: '#eff6ff', padding: 16, borderRadius: 8, marginBottom: 16 }}>
              <div className="text-muted" style={{ fontSize: 13 }}>Estimated EMI</div>
              <div style={{ fontSize: 22, fontWeight: 700, color: '#1e40af' }}>
                {formatCurrency(estimatedEMI)} / month
              </div>
            </div>
          )}

          <div className="flex gap-2">
            <button type="submit" className="btn btn-primary" disabled={submitting}>
              {submitting ? 'Creating...' : 'Create Application'}
            </button>
            <button
              type="button"
              className="btn btn-outline"
              onClick={() => navigate('/branch/applications')}
            >
              Cancel
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};

export default NewApplication;
