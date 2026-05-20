import React, { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { AlertTriangle, Wallet, CalendarClock, AlertOctagon } from 'lucide-react';
import { collectionsApi } from '../../api/collectionsApi';
import StatCard from '../../components/common/StatCard';
import Loader from '../../components/common/Loader';
import Badge from '../../components/common/Badge';
import { formatCurrency, formatCurrencyCompact } from '../../utils/helpers';

const CollectionsDashboard = () => {
  const navigate = useNavigate();
  const [overdue, setOverdue] = useState([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const fetch = async () => {
      try {
        const data = await collectionsApi.getOverdueAccounts();
        setOverdue(Array.isArray(data) ? data : (data?.content || data?.accounts || []));
      } catch {
        // handled
      } finally {
        setLoading(false);
      }
    };
    fetch();
  }, []);

  if (loading) return <Loader />;

  const bucket0 = overdue.filter((o) => o.currentBucket === '0-30').length;
  const bucket30 = overdue.filter((o) => o.currentBucket === '31-60').length;
  const bucket60 = overdue.filter((o) => o.currentBucket === '61-90').length;
  const bucket90 = overdue.filter((o) => o.currentBucket === '90+').length;
  const totalOverdue = overdue.reduce((s, o) => s + (o.overdueAmount || 0), 0);

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Collections Dashboard</h1>
          <p className="page-subtitle">Track overdue accounts and recovery</p>
        </div>
      </div>

      <div className="stats-grid">
        <StatCard label="Total Overdue Accounts" value={overdue.length} icon={<AlertTriangle size={22} strokeWidth={1.7} />} type="danger" />
        <StatCard
          label="Total Overdue Amount"
          value={formatCurrencyCompact(totalOverdue)}
          icon={<Wallet size={22} strokeWidth={1.7} />}
          type="warning"
        />
        <StatCard label="0-30 Days" value={bucket0} icon={<CalendarClock size={22} strokeWidth={1.7} />} />
        <StatCard label="90+ Days" value={bucket90} icon={<AlertOctagon size={22} strokeWidth={1.7} />} type="danger" />
      </div>

      <div className="stats-grid">
        <StatCard label="0-30 Bucket" value={bucket0} type="warning" />
        <StatCard label="31-60 Bucket" value={bucket30} type="warning" />
        <StatCard label="61-90 Bucket" value={bucket60} type="danger" />
        <StatCard label="90+ Bucket (NPA)" value={bucket90} type="danger" />
      </div>

      <div className="card">
        <div className="flex-between mb-4">
          <h3 className="card-title">Overdue Accounts</h3>
          <button
            className="btn btn-outline btn-sm"
            onClick={() => navigate('/collections/overdue')}
          >
            View All
          </button>
        </div>
        {overdue.length === 0 ? (
          <p className="text-muted">No overdue accounts.</p>
        ) : (
          <div className="table-container">
            <table className="table">
              <thead>
                <tr>
                  <th>Loan No.</th>
                  <th>Customer</th>
                  <th>DPD</th>
                  <th>Bucket</th>
                  <th>Overdue Amount</th>
                  <th>Last Action</th>
                </tr>
              </thead>
              <tbody>
                {overdue.slice(0, 8).map((o) => (
                  <tr key={o.loanId}>
                    <td><strong>LN-{o.loanId}</strong></td>
                    <td>{o.customerName || '-'}</td>
                    <td>{o.dpd} days</td>
                    <td><Badge status={o.currentBucket === '90+' ? 'NPA' : 'Overdue'} label={o.currentBucket} /></td>
                    <td>{formatCurrency(o.overdueAmount || 0)}</td>
                    <td>-</td>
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

export default CollectionsDashboard;
