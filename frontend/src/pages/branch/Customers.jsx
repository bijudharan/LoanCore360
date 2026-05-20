import React, { useEffect, useState } from 'react';
import { Users } from 'lucide-react';
import { customerApi } from '../../api/customerApi';
import Loader from '../../components/common/Loader';
import Badge from '../../components/common/Badge';
import EmptyState from '../../components/common/EmptyState';
import Modal from '../../components/common/Modal';
import { formatDate } from '../../utils/helpers';
import { CUSTOMER_SEGMENT, KYC_STATUS } from '../../utils/constants';
import { toast } from 'react-toastify';

const blankForm = {
  name: '',
  dob: '',
  contactInfo: '',
  segment: CUSTOMER_SEGMENT.RETAIL,
  kycStatus: KYC_STATUS.PENDING,
};

const Customers = () => {
  const [customers, setCustomers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [showModal, setShowModal] = useState(false);
  const [search, setSearch] = useState('');
  const [editing, setEditing] = useState(null);
  const [formData, setFormData] = useState(blankForm);

  const fetchAll = async () => {
    setLoading(true);
    try {
      const data = await customerApi.getAll();
      setCustomers(data || []);
    } catch {
      setCustomers([]);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchAll();
  }, []);

  const openCreate = () => {
    setEditing(null);
    setFormData(blankForm);
    setShowModal(true);
  };

  const openEdit = (c) => {
    setEditing(c);
    setFormData({
      name: c.name || '',
      dob: c.dob || '',
      contactInfo: c.contactInfo || '',
      segment: c.segment || CUSTOMER_SEGMENT.RETAIL,
      kycStatus: c.kycStatus || KYC_STATUS.PENDING,
    });
    setShowModal(true);
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    try {
      if (editing) {
        await customerApi.update(editing.customerId, formData);
        toast.success('Customer updated');
      } else {
        await customerApi.create(formData);
        toast.success('Customer created');
      }
      setShowModal(false);
      fetchAll();
    } catch {
      // handled
    }
  };

  const handleKyc = async (customerId, kycStatus) => {
    try {
      await customerApi.updateKyc(customerId, kycStatus);
      toast.success(`KYC ${kycStatus.toLowerCase()}`);
      fetchAll();
    } catch {
      // handled
    }
  };

  const handleDelete = async (id) => {
    if (!window.confirm('Delete this customer?')) return;
    try {
      await customerApi.delete(id);
      toast.success('Customer deleted');
      fetchAll();
    } catch {
      // handled
    }
  };

  const filtered = customers.filter(
    (c) =>
      !search ||
      c.name?.toLowerCase().includes(search.toLowerCase()) ||
      c.contactInfo?.toLowerCase().includes(search.toLowerCase())
  );

  if (loading) return <Loader />;

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Customers</h1>
          <p className="page-subtitle">Manage customer records and KYC</p>
        </div>
        <button className="btn btn-primary" onClick={openCreate}>
          + Add Customer
        </button>
      </div>

      <div className="card">
        <input
          type="text"
          className="form-control"
          placeholder="Search by name or contact info..."
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          style={{ marginBottom: 16 }}
        />

        {filtered.length === 0 ? (
          <EmptyState icon={<Users size={28} strokeWidth={1.6} />} title="No customers found" />
        ) : (
          <div className="table-container">
            <table className="table">
              <thead>
                <tr>
                  <th>ID</th>
                  <th>Name</th>
                  <th>DOB</th>
                  <th>Contact</th>
                  <th>Segment</th>
                  <th>KYC</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {filtered.map((c) => (
                  <tr key={c.customerId}>
                    <td>#{c.customerId}</td>
                    <td><strong>{c.name}</strong></td>
                    <td>{formatDate(c.dob)}</td>
                    <td>{c.contactInfo}</td>
                    <td>{c.segment}</td>
                    <td><Badge status={c.kycStatus} /></td>
                    <td><Badge status={c.customerStatus || c.status} /></td>
                    <td>
                      {c.kycStatus !== KYC_STATUS.VERIFIED && (
                        <button
                          className="btn btn-success btn-sm"
                          onClick={() => handleKyc(c.customerId, KYC_STATUS.VERIFIED)}
                        >
                          Verify
                        </button>
                      )}
                      {' '}
                      <button
                        className="btn btn-outline btn-sm"
                        onClick={() => openEdit(c)}
                      >
                        Edit
                      </button>
                      {' '}
                      <button
                        className="btn btn-danger btn-sm"
                        onClick={() => handleDelete(c.customerId)}
                      >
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

      <Modal
        isOpen={showModal}
        onClose={() => setShowModal(false)}
        title={editing ? 'Edit Customer' : 'Add New Customer'}
      >
        <form onSubmit={handleSubmit}>
          <div className="form-group">
            <label className="form-label">Full Name *</label>
            <input
              type="text"
              className="form-control"
              value={formData.name}
              onChange={(e) => setFormData({ ...formData, name: e.target.value })}
              required
            />
          </div>
          <div className="form-row">
            <div className="form-group">
              <label className="form-label">Date of Birth *</label>
              <input
                type="date"
                className="form-control"
                value={formData.dob}
                onChange={(e) => setFormData({ ...formData, dob: e.target.value })}
                required
              />
            </div>
            <div className="form-group">
              <label className="form-label">Segment *</label>
              <select
                className="form-control"
                value={formData.segment}
                onChange={(e) => setFormData({ ...formData, segment: e.target.value })}
              >
                <option value={CUSTOMER_SEGMENT.RETAIL}>Retail</option>
                <option value={CUSTOMER_SEGMENT.CORPORATE}>Corporate</option>
              </select>
            </div>
          </div>
          <div className="form-row">
            <div className="form-group">
              <label className="form-label">Contact Info (email or phone) *</label>
              <input
                type="text"
                className="form-control"
                value={formData.contactInfo}
                onChange={(e) => setFormData({ ...formData, contactInfo: e.target.value })}
                required
              />
            </div>
            <div className="form-group">
              <label className="form-label">KYC Status *</label>
              <select
                className="form-control"
                value={formData.kycStatus}
                onChange={(e) => setFormData({ ...formData, kycStatus: e.target.value })}
              >
                <option value={KYC_STATUS.PENDING}>Pending</option>
                <option value={KYC_STATUS.VERIFIED}>Verified</option>
                <option value={KYC_STATUS.REJECTED}>Rejected</option>
              </select>
            </div>
          </div>
          <button type="submit" className="btn btn-primary">
            {editing ? 'Update' : 'Create'} Customer
          </button>
        </form>
      </Modal>
    </div>
  );
};

export default Customers;
