import React, { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Landmark } from 'lucide-react';
import { productApi } from '../../api/productApi';
import Loader from '../../components/common/Loader';
import Badge from '../../components/common/Badge';
import EmptyState from '../../components/common/EmptyState';
import Modal from '../../components/common/Modal';
import { formatCurrency } from '../../utils/helpers';
import { PRODUCT_CATEGORIES, INTEREST_METHODS } from '../../utils/constants';
import { toast } from 'react-toastify';

const Products = () => {
  const navigate = useNavigate();
  const [products, setProducts] = useState([]);
  const [loading, setLoading] = useState(true);
  const [showModal, setShowModal] = useState(false);
  const [editing, setEditing] = useState(null);
  // Note: there is no `interestRate` field here. Rates are managed per-product
  // on Admin → Interest Rules (date-bounded entries that drive what the
  // approver / EMI calculator actually use).
  const [formData, setFormData] = useState({
    name: '',
    productCategory: 'TERM_LOAN',
    minAmount: '',
    maxAmount: '',
    minTenure: '',
    maxTenure: '',
    interestMethod: 'REDUCING_RATE',
    status: 'ACTIVE',
  });

  const fetch = async () => {
    try {
      const data = await productApi.getAll();
      setProducts(Array.isArray(data) ? data : (data?.content || []));
    } catch {
      // handled
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetch();
  }, []);

  const openCreate = () => {
    setEditing(null);
    setFormData({
      name: '',
      productCategory: 'TERM_LOAN',
      minAmount: '',
      maxAmount: '',
      minTenure: '',
      maxTenure: '',
      interestMethod: 'REDUCING_RATE',
      status: 'ACTIVE',
    });
    setShowModal(true);
  };

  const openEdit = (p) => {
    setEditing(p);
    setFormData({
      name: p.name || '',
      productCategory: p.productCategory || p.category || 'TERM_LOAN',
      minAmount: p.minAmount?.toString() || '',
      maxAmount: p.maxAmount?.toString() || '',
      minTenure: p.minTenure?.toString() || '',
      maxTenure: p.maxTenure?.toString() || '',
      interestMethod: p.interestMethod || 'REDUCING_RATE',
      status: p.status || 'ACTIVE',
    });
    setShowModal(true);
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    const payload = {
      ...formData,
      minAmount: parseFloat(formData.minAmount),
      maxAmount: parseFloat(formData.maxAmount),
      minTenure: parseInt(formData.minTenure),
      maxTenure: parseInt(formData.maxTenure),
    };
    try {
      if (editing) {
        await productApi.update(editing.productId, payload);
        toast.success('Product updated');
        setShowModal(false);
        fetch();
      } else {
        const created = await productApi.create(payload);
        toast.success('Product created. Set the interest rate next.');
        setShowModal(false);
        // Send the admin straight to Interest Rules so they don't forget to
        // attach a rate. Without an active rule, the approver page falls back
        // to the default 10% rate, which is almost never what's intended.
        const newId = created?.productId || created?.data?.productId;
        if (newId) {
          navigate(`/admin/interest-rules?productId=${newId}`);
        } else {
          navigate('/admin/interest-rules');
        }
      }
    } catch {
      // handled
    }
  };

  const handleDelete = async (id) => {
    if (!window.confirm('Delete this product?')) return;
    try {
      await productApi.delete(id);
      toast.success('Product deleted');
      fetch();
    } catch {
      // handled
    }
  };

  // Backend rejects DELETE on ACTIVE products (HTTP 422). The admin must
  // explicitly transition status before deletion. We expose this as a
  // Deactivate / Reactivate toggle right next to Edit.
  const handleChangeStatus = async (id, nextStatus) => {
    const verb = nextStatus === 'ACTIVE' ? 'reactivate' : 'deactivate';
    if (!window.confirm(`Are you sure you want to ${verb} this product?`)) return;
    try {
      await productApi.changeStatus(id, nextStatus);
      toast.success(`Product ${verb}d`);
      fetch();
    } catch {
      // handled by axios interceptor
    }
  };

  if (loading) return <Loader />;

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Loan Products</h1>
          <p className="page-subtitle">Configure loan products and parameters</p>
        </div>
        <button className="btn btn-primary" onClick={openCreate}>
          + New Product
        </button>
      </div>

      {products.length === 0 ? (
        <EmptyState icon={<Landmark size={28} strokeWidth={1.6} />} title="No loan products" message="Create your first product" />
      ) : (
        <div className="table-container">
          <table className="table">
            <thead>
              <tr>
                <th>ID</th>
                <th>Name</th>
                <th>Category</th>
                <th>Amount Range</th>
                <th>Tenure</th>
                <th>Method</th>
                <th>Status</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {products.map((p) => (
                <tr key={p.productId}>
                  <td>#{p.productId}</td>
                  <td><strong>{p.name}</strong></td>
                  <td>{p.productCategory || p.category}</td>
                  <td>{formatCurrency(p.minAmount)} - {formatCurrency(p.maxAmount)}</td>
                  <td>{p.minTenure}-{p.maxTenure}m</td>
                  <td>{p.interestMethod}</td>
                  <td><Badge status={p.status} /></td>
                  <td style={{ whiteSpace: 'nowrap' }}>
                    <div style={{ display: 'inline-flex', gap: 6 }}>
                      <button className="btn btn-outline btn-sm" onClick={() => openEdit(p)}>
                        Edit
                      </button>
                      <button
                        className="btn btn-outline btn-sm"
                        onClick={() => navigate(`/admin/interest-rules?productId=${p.productId}`)}
                        title="Open Interest Rules for this product"
                      >
                        Rates
                      </button>
                      {p.status === 'ACTIVE' ? (
                        <button
                          className="btn btn-warning btn-sm"
                          onClick={() => handleChangeStatus(p.productId, 'INACTIVE')}
                          title="Active products cannot be deleted. Deactivate first."
                        >
                          Deactivate
                        </button>
                      ) : (
                        <>
                          <button
                            className="btn btn-outline btn-sm"
                            onClick={() => handleChangeStatus(p.productId, 'ACTIVE')}
                          >
                            Reactivate
                          </button>
                          <button
                            className="btn btn-danger btn-sm"
                            onClick={() => handleDelete(p.productId)}
                          >
                            Delete
                          </button>
                        </>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <Modal
        isOpen={showModal}
        onClose={() => setShowModal(false)}
        title={editing ? 'Edit Product' : 'New Product'}
        size="lg"
      >
        <form onSubmit={handleSubmit}>
          <div
            style={{
              background: '#eff6ff',
              border: '1px solid #93c5fd',
              padding: 12,
              borderRadius: 6,
              marginBottom: 16,
              fontSize: 13,
            }}
          >
            <strong>Note:</strong> Interest rates are not configured here. After
            saving the product, set its rate on{' '}
            <strong>Admin → Interest Rules</strong>. Rates are date-bounded
            (with effectiveFrom / effectiveTo) so historical loans keep the
            rate they were disbursed at.
          </div>
          <div className="form-row">
            <div className="form-group">
              <label className="form-label">Name *</label>
              <input
                type="text"
                className="form-control"
                value={formData.name}
                onChange={(e) => setFormData({ ...formData, name: e.target.value })}
                required
              />
            </div>
            <div className="form-group">
              <label className="form-label">Category *</label>
              <select
                className="form-control"
                value={formData.productCategory}
                onChange={(e) => setFormData({ ...formData, productCategory: e.target.value })}
              >
                {PRODUCT_CATEGORIES.map((c) => (
                  <option key={c} value={c}>{c}</option>
                ))}
              </select>
            </div>
          </div>
          <div className="form-row">
            <div className="form-group">
              <label className="form-label">Min Amount *</label>
              <input
                type="number"
                className="form-control"
                value={formData.minAmount}
                onChange={(e) => setFormData({ ...formData, minAmount: e.target.value })}
                required
              />
            </div>
            <div className="form-group">
              <label className="form-label">Max Amount *</label>
              <input
                type="number"
                className="form-control"
                value={formData.maxAmount}
                onChange={(e) => setFormData({ ...formData, maxAmount: e.target.value })}
                required
              />
            </div>
          </div>
          <div className="form-row">
            <div className="form-group">
              <label className="form-label">Min Tenure (months) *</label>
              <input
                type="number"
                className="form-control"
                value={formData.minTenure}
                onChange={(e) => setFormData({ ...formData, minTenure: e.target.value })}
                required
              />
            </div>
            <div className="form-group">
              <label className="form-label">Max Tenure (months) *</label>
              <input
                type="number"
                className="form-control"
                value={formData.maxTenure}
                onChange={(e) => setFormData({ ...formData, maxTenure: e.target.value })}
                required
              />
            </div>
          </div>
          <div className="form-group">
            <label className="form-label">Interest Method *</label>
            <select
              className="form-control"
              value={formData.interestMethod}
              onChange={(e) =>
                setFormData({ ...formData, interestMethod: e.target.value })
              }
            >
              {INTEREST_METHODS.map((m) => (
                <option key={m} value={m}>{m}</option>
              ))}
            </select>
            <small className="text-muted" style={{ fontSize: 12 }}>
              Whether interest is computed on a flat or reducing balance.
              The actual <strong>rate value</strong> is set per-product on the
              Interest Rules page.
            </small>
          </div>
          <div className="form-group">
            <label className="form-label">Status</label>
            <select
              className="form-control"
              value={formData.status}
              onChange={(e) => setFormData({ ...formData, status: e.target.value })}
            >
              <option value="ACTIVE">Active</option>
              <option value="INACTIVE">Inactive</option>
            </select>
          </div>
          <button type="submit" className="btn btn-primary">
            {editing ? 'Update' : 'Create'} Product
          </button>
        </form>
      </Modal>
    </div>
  );
};

export default Products;
