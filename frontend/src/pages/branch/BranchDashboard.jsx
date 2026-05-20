import React, { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Users, FilePlus, Upload, CheckCircle2 } from 'lucide-react';
import { applicationApi } from '../../api/applicationApi';
import { customerApi } from '../../api/customerApi';
import StatCard from '../../components/common/StatCard';
import Loader from '../../components/common/Loader';
import Badge from '../../components/common/Badge';
import { formatCurrency, formatDate, formatStatusLabel } from '../../utils/helpers';
import { APPLICATION_STATUS } from '../../utils/constants';

const BranchDashboard = () => {
  const navigate = useNavigate();
  const [apps, setApps] = useState([]);
  const [customerCount, setCustomerCount] = useState(0);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const fetch = async () => {
      try {
        const [applicationsResp, count] = await Promise.all([
          applicationApi.getAll().catch(() => []),
          customerApi.getCount().catch(() => 0),
        ]);
        setApps(applicationsResp || []);
        setCustomerCount(typeof count === 'number' ? count : count?.count || 0);
      } catch {
        // handled
      } finally {
        setLoading(false);
      }
    };
    fetch();
  }, []);

  if (loading) return <Loader />;

  const draftCount = apps.filter((a) => a.status === APPLICATION_STATUS.DRAFT).length;
  const submittedCount = apps.filter(
    (a) => a.status === APPLICATION_STATUS.SUBMITTED || a.status === APPLICATION_STATUS.UNDER_REVIEW
  ).length;
  const approvedCount = apps.filter((a) => a.status === APPLICATION_STATUS.APPROVED).length;

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Branch Dashboard</h1>
          <p className="page-subtitle">Manage applications and customers</p>
        </div>
        <button className="btn btn-primary" onClick={() => navigate('/branch/new-application')}>
          + New Application
        </button>
      </div>

      <div className="stats-grid">
        <StatCard label="Total Customers" value={customerCount} icon={<Users size={22} strokeWidth={1.7} />} />
        <StatCard label="Draft Applications" value={draftCount} icon={<FilePlus size={22} strokeWidth={1.7} />} />
        <StatCard label="Submitted / In Review" value={submittedCount} icon={<Upload size={22} strokeWidth={1.7} />} type="warning" />
        <StatCard label="Approved" value={approvedCount} icon={<CheckCircle2 size={22} strokeWidth={1.7} />} type="success" />
      </div>

      <div className="card">
        <div className="flex-between mb-4">
          <h3 className="card-title">Recent Applications</h3>
          <button
            className="btn btn-outline btn-sm"
            onClick={() => navigate('/branch/applications')}
          >
            View All
          </button>
        </div>
        {apps.length === 0 ? (
          <p className="text-muted">No applications yet</p>
        ) : (
          <div className="table-container">
            <table className="table">
              <thead>
                <tr>
                  <th>App ID</th>
                  <th>Customer</th>
                  <th>Amount</th>
                  <th>Tenure</th>
                  <th>Date</th>
                  <th>Status</th>
                </tr>
              </thead>
              <tbody>
                {apps.slice(0, 8).map((a) => (
                  <tr key={a.applicationId}>
                    <td>#{a.applicationId}</td>
                    <td>{a.customerName || `#${a.customerId}`}</td>
                    <td>{formatCurrency(a.requestedAmount)}</td>
                    <td>{a.tenureMonths} mo</td>
                    <td>{formatDate(a.applicationDate)}</td>
                    <td><Badge status={a.status} label={formatStatusLabel(a.status)} /></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
};

export default BranchDashboard;
