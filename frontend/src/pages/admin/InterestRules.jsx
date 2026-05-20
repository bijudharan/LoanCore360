import React, { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { TrendingUp, Trash2 } from 'lucide-react';
import { productApi } from '../../api/productApi';
import Loader from '../../components/common/Loader';
import EmptyState from '../../components/common/EmptyState';
import Modal from '../../components/common/Modal';
import { formatDate } from '../../utils/helpers';
import { toast } from 'react-toastify';

const InterestRules = () => {
  // The Admin Products page links here as /admin/interest-rules?productId=N.
  // Reading that query param on mount means the rules show immediately;
  // previously the user had to re-pick the product from the dropdown, which
  // looked broken.
  const [searchParams] = useSearchParams();
  const initialProductId = searchParams.get('productId') || '';

  const [products, setProducts] = useState([]);
  const [selectedProduct, setSelectedProduct] = useState(initialProductId);
  const [rules, setRules] = useState([]);
  const [loading, setLoading] = useState(true);
  const [showModal, setShowModal] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState(null);
  const [formData, setFormData] = useState({
    rate: '',
    effectiveFrom: new Date().toISOString().split('T')[0],
    effectiveTo: '',
  });

  // Load product list once on mount. If the URL handed us a productId, also
  // kick off the rules fetch so the table is populated by the time the user
  // sees the page.
  useEffect(() => {
    const fetch = async () => {
      try {
        const data = await productApi.getAll();
        setProducts(Array.isArray(data) ? data : (data?.content || []));
        if (initialProductId) {
          await loadRulesFor(initialProductId);
        }
      } catch {
        // handled by axios interceptor
      } finally {
        setLoading(false);
      }
    };
    fetch();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  // Pure fetcher - no state setter for selectedProduct, so it can be reused
  // by the initial-mount call (which already has the id) and the dropdown
  // onChange path.
  const loadRulesFor = async (productId) => {
    try {
      const data = await productApi.getInterestRules(productId);
      setRules(Array.isArray(data) ? data : (data?.content || []));
    } catch {
      setRules([]);
    }
  };

  const handleProductChange = async (productId) => {
    setSelectedProduct(productId);
    if (productId) {
      await loadRulesFor(productId);
    } else {
      setRules([]);
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    try {
      // Backend DTO uses LocalDate for effectiveTo, with null meaning open-ended.
      // An empty-string "" fails Jackson date parsing and the server returns 400,
      // so we coerce blank → null here.
      await productApi.addInterestRule(selectedProduct, {
        rate: parseFloat(formData.rate),
        effectiveFrom: formData.effectiveFrom,
        effectiveTo: formData.effectiveTo || null,
      });
      toast.success('Interest rule added');
      setShowModal(false);
      setFormData({
        rate: '',
        effectiveFrom: new Date().toISOString().split('T')[0],
        effectiveTo: '',
      });
      loadRulesFor(selectedProduct);
    } catch {
      // handled
    }
  };

  const handleDelete = async () => {
    if (!deleteTarget) return;
    try {
      await productApi.deleteInterestRule(selectedProduct, deleteTarget.ruleId);
      toast.success(`Rule #${deleteTarget.ruleId} deleted`);
      setDeleteTarget(null);
      loadRulesFor(selectedProduct);
    } catch {
      // handled
    }
  };

  if (loading) return <Loader />;

  return (
    <div>
      <div className="page-header">
        <h1 className="page-title">Interest Rules</h1>
      </div>

      <div className="card">
        <div className="form-group">
          <label className="form-label">Select Product</label>
          <select
            className="form-control"
            value={selectedProduct}
            onChange={(e) => handleProductChange(e.target.value)}
          >
            <option value="">Select a product</option>
            {products.map((p) => (
              <option key={p.productId} value={p.productId}>
                {p.name}
              </option>
            ))}
          </select>
        </div>
      </div>

      {selectedProduct && (
        <div className="card">
          <div className="flex-between mb-4">
            <h3 className="card-title">Interest Rules</h3>
            <button className="btn btn-primary btn-sm" onClick={() => setShowModal(true)}>
              + Add Rule
            </button>
          </div>
          {rules.length === 0 ? (
            <EmptyState icon={<TrendingUp size={28} strokeWidth={1.6} />} title="No interest rules" />
          ) : (
            <div className="table-container">
              <table className="table">
                <thead>
                  <tr>
                    <th>Rule ID</th>
                    <th>Rate (%)</th>
                    <th>Effective From</th>
                    <th>Effective To</th>
                    <th style={{ width: 90 }}>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {rules.map((r) => (
                    <tr key={r.ruleId}>
                      <td>#{r.ruleId}</td>
                      <td><strong>{r.rate}%</strong></td>
                      <td>{formatDate(r.effectiveFrom)}</td>
                      <td>{r.effectiveTo ? formatDate(r.effectiveTo) : 'Ongoing'}</td>
                      <td>
                        <button
                          className="btn btn-danger btn-sm"
                          title="Delete rule"
                          onClick={() => setDeleteTarget(r)}
                          style={{ display: 'inline-flex', alignItems: 'center', gap: 4 }}
                        >
                          <Trash2 size={14} strokeWidth={1.8} />
                          Delete
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      <Modal
        isOpen={showModal}
        onClose={() => setShowModal(false)}
        title="Add Interest Rule"
      >
        <form onSubmit={handleSubmit}>
          <div className="form-group">
            <label className="form-label">Rate (%) *</label>
            <input
              type="number"
              step="0.01"
              className="form-control"
              value={formData.rate}
              onChange={(e) => setFormData({ ...formData, rate: e.target.value })}
              required
            />
          </div>
          <div className="form-row">
            <div className="form-group">
              <label className="form-label">Effective From *</label>
              <input
                type="date"
                className="form-control"
                value={formData.effectiveFrom}
                onChange={(e) =>
                  setFormData({ ...formData, effectiveFrom: e.target.value })
                }
                required
              />
            </div>
            <div className="form-group">
              <label className="form-label">Effective To</label>
              <input
                type="date"
                className="form-control"
                value={formData.effectiveTo}
                onChange={(e) =>
                  setFormData({ ...formData, effectiveTo: e.target.value })
                }
              />
            </div>
          </div>
          <button type="submit" className="btn btn-primary">Add Rule</button>
        </form>
      </Modal>

      {/* Delete confirmation - small modal so admins can't nuke a rule with a
          single accidental click on the trash icon. */}
      <Modal
        isOpen={!!deleteTarget}
        onClose={() => setDeleteTarget(null)}
        title="Delete interest rule?"
      >
        {deleteTarget && (
          <div>
            <p style={{ marginBottom: 16 }}>
              Permanently delete rule <strong>#{deleteTarget.ruleId}</strong>
              {' '}({deleteTarget.rate}% effective {formatDate(deleteTarget.effectiveFrom)})?
              {' '}This cannot be undone, and any new loan account created for
              this product after deletion will fail until a fresh rule is
              configured.
            </p>
            <div style={{ display: 'flex', gap: 8, justifyContent: 'flex-end' }}>
              <button
                className="btn btn-outline"
                onClick={() => setDeleteTarget(null)}
              >
                Cancel
              </button>
              <button
                className="btn btn-danger"
                onClick={handleDelete}
                style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}
              >
                <Trash2 size={16} strokeWidth={1.8} />
                Delete
              </button>
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
};

export default InterestRules;
