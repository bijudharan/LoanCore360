import React, { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Users,
  Briefcase,
  Send,
  AlertTriangle,
  Landmark,
  Clock,
  Wallet,
  AlertCircle,
} from 'lucide-react';
import { analyticsApi } from '../../api/analyticsApi';
import { customerApi } from '../../api/customerApi';
import { applicationApi } from '../../api/applicationApi';
import { productApi } from '../../api/productApi';
import StatCard from '../../components/common/StatCard';
import Loader from '../../components/common/Loader';
import { formatCurrency, formatCurrencyCompact } from '../../utils/helpers';
import { APPLICATION_STATUS } from '../../utils/constants';

const ICON_SIZE = 22;
const ICON_STROKE = 1.7;

const AdminDashboard = () => {
  const navigate = useNavigate();
  const [portfolio, setPortfolio] = useState(null);
  const [npa, setNpa] = useState(null);
  const [customerCount, setCustomerCount] = useState(0);
  const [pendingCount, setPendingCount] = useState(0);
  const [productCount, setProductCount] = useState(0);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const fetch = async () => {
      try {
        const [p, n, cCount, submitted, underReview, products] = await Promise.all([
          analyticsApi.getPortfolio().catch(() => null),
          analyticsApi.getNpa().catch(() => null),
          customerApi.getCount().catch(() => 0),
          applicationApi.getByStatus(APPLICATION_STATUS.SUBMITTED).catch(() => []),
          applicationApi.getByStatus(APPLICATION_STATUS.UNDER_REVIEW).catch(() => []),
          productApi.getAll({ size: 1 }).catch(() => null),
        ]);
        setPortfolio(p);
        setNpa(n);
        setCustomerCount(typeof cCount === 'number' ? cCount : cCount?.count || 0);
        setPendingCount((submitted?.length || 0) + (underReview?.length || 0));
        setProductCount(products?.totalElements || products?.length || 0);
      } finally {
        setLoading(false);
      }
    };
    fetch();
  }, []);

  if (loading) return <Loader />;

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Admin Dashboard</h1>
          <p className="page-subtitle">System overview and configuration</p>
        </div>
      </div>

      <div className="stats-grid">
        <StatCard label="Total Customers" value={customerCount} icon={<Users size={ICON_SIZE} strokeWidth={ICON_STROKE} />} />
        <StatCard
          label="Active Loans"
          value={portfolio?.totalActiveLoans ?? portfolio?.activeLoans ?? 0}
          icon={<Briefcase size={ICON_SIZE} strokeWidth={ICON_STROKE} />}
          type="success"
        />
        <StatCard
          label="Total Disbursed"
          value={formatCurrencyCompact(portfolio?.totalDisbursedAmount ?? portfolio?.totalDisbursed ?? 0)}
          icon={<Send size={ICON_SIZE} strokeWidth={ICON_STROKE} />}
        />
        <StatCard
          label="NPA Ratio"
          value={`${Number(npa?.npaRatio ?? 0).toFixed(2)}%`}
          icon={<AlertTriangle size={ICON_SIZE} strokeWidth={ICON_STROKE} />}
          type="danger"
        />
      </div>

      <div className="stats-grid">
        <StatCard label="Loan Products" value={productCount} icon={<Landmark size={ICON_SIZE} strokeWidth={ICON_STROKE} />} />
        <StatCard label="Pending Approvals" value={pendingCount} icon={<Clock size={ICON_SIZE} strokeWidth={ICON_STROKE} />} type="warning" />
        <StatCard
          label="Total Loan Value"
          value={formatCurrencyCompact(portfolio?.totalSanctionedAmount ?? portfolio?.totalLoanAmount ?? 0)}
          icon={<Wallet size={ICON_SIZE} strokeWidth={ICON_STROKE} />}
        />
        <StatCard
          label="NPA Accounts"
          value={npa?.totalNpaAccounts ?? npa?.npaCount ?? 0}
          icon={<AlertCircle size={ICON_SIZE} strokeWidth={ICON_STROKE} />}
          type="danger"
        />
      </div>

      <div className="card">
        <h3 className="card-title">Quick Actions</h3>
        <div className="flex gap-2" style={{ flexWrap: 'wrap' }}>
          <button className="btn btn-primary" onClick={() => navigate('/admin/products')}>
            Manage Products
          </button>
          <button className="btn btn-primary" onClick={() => navigate('/admin/users')}>
            Manage Users
          </button>
          <button className="btn btn-primary" onClick={() => navigate('/admin/reports')}>
            View Reports
          </button>
          <button className="btn btn-primary" onClick={() => navigate('/admin/audit-logs')}>
            Audit Logs
          </button>
        </div>
      </div>
    </div>
  );
};

export default AdminDashboard;
