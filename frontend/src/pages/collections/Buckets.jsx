import React, { useEffect, useState } from 'react';
import { collectionsApi } from '../../api/collectionsApi';
import Loader from '../../components/common/Loader';
import { formatCurrency } from '../../utils/helpers';
import { DELINQUENCY_BUCKETS } from '../../utils/constants';

const Buckets = () => {
  const [accounts, setAccounts] = useState([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const fetch = async () => {
      try {
        const data = await collectionsApi.getOverdueAccounts();
        setAccounts(Array.isArray(data) ? data : (data?.content || data?.accounts || []));
      } catch {
        // handled
      } finally {
        setLoading(false);
      }
    };
    fetch();
  }, []);

  if (loading) return <Loader />;

  const summary = DELINQUENCY_BUCKETS.map((bucket) => {
    const items = accounts.filter((a) => a.currentBucket === bucket);
    return {
      bucket,
      count: items.length,
      totalOverdue: items.reduce((s, i) => s + (i.overdueAmount || 0), 0),
    };
  });

  const grandTotal = accounts.reduce((s, a) => s + (a.overdueAmount || 0), 0);

  return (
    <div>
      <div className="page-header">
        <h1 className="page-title">Bucket Analysis</h1>
      </div>

      <div className="stats-grid">
        {summary.map((s) => (
          <div
            key={s.bucket}
            className={`stat-card ${
              s.bucket === '90+' ? 'danger' : s.bucket === '61-90' ? 'warning' : ''
            }`}
          >
            <div className="stat-label">Bucket {s.bucket}</div>
            <div className="stat-value">{s.count}</div>
            <div className="stat-change" style={{ color: '#64748b' }}>
              {formatCurrency(s.totalOverdue)}
            </div>
          </div>
        ))}
      </div>

      <div className="card">
        <h3 className="card-title">Bucket-wise Distribution</h3>
        <div className="table-container">
          <table className="table">
            <thead>
              <tr>
                <th>Bucket</th>
                <th>Account Count</th>
                <th>Total Overdue</th>
                <th>% of Portfolio</th>
              </tr>
            </thead>
            <tbody>
              {summary.map((s) => (
                <tr key={s.bucket}>
                  <td><strong>{s.bucket} Days</strong></td>
                  <td>{s.count}</td>
                  <td>{formatCurrency(s.totalOverdue)}</td>
                  <td>
                    {grandTotal > 0
                      ? ((s.totalOverdue / grandTotal) * 100).toFixed(1)
                      : 0}
                    %
                  </td>
                </tr>
              ))}
              <tr style={{ background: '#f1f5f9', fontWeight: 600 }}>
                <td>Total</td>
                <td>{accounts.length}</td>
                <td>{formatCurrency(grandTotal)}</td>
                <td>100%</td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};

export default Buckets;
