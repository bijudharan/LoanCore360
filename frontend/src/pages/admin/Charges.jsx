import React, { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { Receipt, Trash2 } from 'lucide-react';
import { productApi } from '../../api/productApi';
import Loader from '../../components/common/Loader';
import EmptyState from '../../components/common/EmptyState';
import Modal from '../../components/common/Modal';
import { formatCurrency } from '../../utils/helpers';
import { toast } from 'react-toastify';

const Charges = () => {
  // Same pattern as InterestRules: the Admin Products page links here with
  // ?productId=N, so respect it on mount and skip the dropdown dance.
  const [searchParams] = useSearchParams();
  const initialProductId = searchParams.get('productId') || '';

  const [products, setProducts] = useState([]);
  const [selectedProduct, setSelectedProduct] = useState(initialProductId);
  const [charges, setCharges] = useState([]);
  const [loading, setLoading] = useState(true);
  const [showModal, setShowModal] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState(null);
  // ChargeMode wire values are uppercase (FLAT / PERCENT) - see
  // utils/constants.js note and ChargeMode enum @JsonProperty annotations.
  const [formData, setFormData] = useState({
    chargeType: 'Processing',
    amount: '',
    mode: 'FLAT',
  });

  useEffect(() => {
    const fetch = async () => {
      try {
        const data = await productApi.getAll();
        setProducts(Array.isArray(data) ? data : (data?.content || []));
        if (initialProductId) {
          await loadChargesFor(initialProductId);
        }
      } catch {
        // handled
      } finally {
        setLoading(false);
      }
    };
    fetch();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const loadChargesFor = async (productId) => {
    try {
      const data = await productApi.getChargeRules(productId);
      setCharges(Array.isArray(data) ? data : (data?.content || []));
    } catch {
      setCharges([]);
    }
  };

  const handleProductChange = async (productId) => {
    setSelectedProduct(productId);
    if (productId) {
      await loadChargesFor(productId);
    } else {
      setCharges([]);
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    try {
      await productApi.addChargeRule(selectedProduct, {
        ...formData,
        amount: parseFloat(formData.amount),
      });
      toast.success('Charge added');
      setShowModal(false);
      setFormData({ chargeType: 'Processing', amount: '', mode: 'FLAT' });
      loadChargesFor(selectedProduct);
    } catch {
      // handled
    }
  };

  const handleDelete = async () => {
    if (!deleteTarget) return;
    try {
      await productApi.deleteChargeRule(selectedProduct, deleteTarget.chargeId);
      toast.success(`Charge #${deleteTarget.chargeId} deleted`);
      setDeleteTarget(null);
      loadChargesFor(selectedProduct);
    } catch {
      // handled
    }
  };

  if (loading) return <Loader />;

  return (
    <div>
      <div className="page-header">
        <h1 className="page-title">Charges Configuration</h1>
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
            <h3 className="card-title">Charges</h3>
            <button className="btn btn-primary btn-sm" onClick={() => setShowModal(true)}>
              + Add Charge
            </button>
          </div>
          {charges.length === 0 ? (
            <EmptyState icon={<Receipt size={28} strokeWidth={1.6} />} title="No charges configured" />
          ) : (
            <div className="table-container">
              <table className="table">
                <thead>
                  <tr>
                    <th>Charge ID</th>
                    <th>Type</th>
                    <th>Amount/Rate</th>
                    <th>Mode</th>
                    <th style={{ width: 90 }}>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {charges.map((c) => (
                    <tr key={c.chargeId}>
                      <td>#{c.chargeId}</td>
                      <td><strong>{c.chargeType}</strong></td>
                      <td>
                        {c.mode === 'PERCENT'
                          ? `${c.amount}%`
                          : formatCurrency(c.amount)}
                      </td>
                      <td>{c.mode}</td>
                      <td>
                        <button
                          className="btn btn-danger btn-sm"
                          title="Delete charge"
                          onClick={() => setDeleteTarget(c)}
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

      <Modal isOpen={showModal} onClose={() => setShowModal(false)} title="Add Charge">
        <form onSubmit={handleSubmit}>
          <div className="form-group">
            <label className="form-label">Charge Type *</label>
            <select
              className="form-control"
              value={formData.chargeType}
              onChange={(e) => setFormData({ ...formData, chargeType: e.target.value })}
            >
              <option value="Processing">Processing Fee</option>
              <option value="Prepayment">Prepayment Penalty</option>
              <option value="Penal">Penal Charges</option>
            </select>
          </div>
          <div className="form-row">
            <div className="form-group">
              <label className="form-label">Amount/Rate *</label>
              <input
                type="number"
                step="0.01"
                className="form-control"
                value={formData.amount}
                onChange={(e) => setFormData({ ...formData, amount: e.target.value })}
                required
              />
            </div>
            <div className="form-group">
              <label className="form-label">Mode *</label>
              <select
                className="form-control"
                value={formData.mode}
                onChange={(e) => setFormData({ ...formData, mode: e.target.value })}
              >
                <option value="FLAT">Flat Amount</option>
                <option value="PERCENT">Percentage</option>
              </select>
            </div>
          </div>
          <button type="submit" className="btn btn-primary">Add Charge</button>
        </form>
      </Modal>

      <Modal
        isOpen={!!deleteTarget}
        onClose={() => setDeleteTarget(null)}
        title="Delete charge?"
      >
        {deleteTarget && (
          <div>
            <p style={{ marginBottom: 16 }}>
              Permanently delete charge <strong>#{deleteTarget.chargeId}</strong>
              {' '}({deleteTarget.chargeType}, {deleteTarget.mode === 'PERCENT'
                ? `${deleteTarget.amount}%`
                : formatCurrency(deleteTarget.amount)})? This cannot be undone.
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

export default Charges;
