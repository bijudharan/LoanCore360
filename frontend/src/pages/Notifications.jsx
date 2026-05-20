import React, { useEffect, useState, useCallback } from 'react';
import { Bell } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { notificationApi } from '../api/notificationApi';
import Loader from '../components/common/Loader';
import Badge from '../components/common/Badge';
import EmptyState from '../components/common/EmptyState';
import { formatDateTime } from '../utils/helpers';
import { toast } from 'react-toastify';

const Notifications = () => {
  const { user } = useAuth();
  const [notifications, setNotifications] = useState([]);
  const [loading, setLoading] = useState(true);

  const fetchAll = useCallback(async () => {
    if (!user?.userId) {
      setLoading(false);
      return;
    }
    try {
      const data = await notificationApi.getByUser(user.userId);
      setNotifications(data || []);
    } catch {
      setNotifications([]);
    } finally {
      setLoading(false);
    }
  }, [user?.userId]);

  useEffect(() => {
    fetchAll();
  }, [fetchAll]);

  // Re-fetch whenever the tab regains focus. The Topbar bell already polls
  // its unread count, but this page renders the full list - without this,
  // a customer who clicked the bell, switched tabs, then came back here
  // would not see the latest notification until they manually reloaded.
  useEffect(() => {
    const onFocus = () => fetchAll();
    window.addEventListener('focus', onFocus);
    return () => window.removeEventListener('focus', onFocus);
  }, [fetchAll]);

  // After any change (read / delete / clear), tell the Topbar bell badge to
  // refetch its unread count immediately instead of waiting for its 60s tick.
  const refreshBell = () =>
    window.dispatchEvent(new Event('notifications-updated'));

  const markRead = async (id) => {
    try {
      await notificationApi.markRead(id);
      fetchAll();
      refreshBell();
    } catch {
      // handled
    }
  };

  const handleDelete = async (e, id) => {
    e.stopPropagation();
    if (!window.confirm('Delete this notification?')) return;
    try {
      await notificationApi.delete(id);
      toast.success('Notification deleted');
      fetchAll();
      refreshBell();
    } catch {
      // handled
    }
  };

  const handleClearAll = async () => {
    if (!user?.userId) return;
    if (!window.confirm(`Clear all ${notifications.length} notifications? This cannot be undone.`)) return;
    try {
      await notificationApi.deleteAll(user.userId);
      toast.success('All notifications cleared');
      fetchAll();
      refreshBell();
    } catch {
      // handled
    }
  };

  if (loading) return <Loader />;

  const isUnread = (n) =>
    !(n.readStatus === true || n.isRead === true || n.read === true);

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Notifications</h1>
          <p className="page-subtitle">Your alerts and updates</p>
        </div>
        {notifications.length > 0 && (
          <button className="btn btn-danger" onClick={handleClearAll}>
            Clear All
          </button>
        )}
      </div>

      {notifications.length === 0 ? (
        <EmptyState icon={<Bell size={28} strokeWidth={1.6} />} title="No notifications" />
      ) : (
        <div className="card">
          {notifications.map((n) => {
            const id = n.id || n.notificationId;
            return (
              <div
                key={id}
                style={{
                  padding: 16,
                  borderBottom: '1px solid #e2e8f0',
                  background: isUnread(n) ? '#eff6ff' : 'transparent',
                  cursor: isUnread(n) ? 'pointer' : 'default',
                  borderRadius: 6,
                  marginBottom: 8,
                }}
                onClick={() => isUnread(n) && markRead(id)}
              >
                <div className="flex-between mb-4">
                  {n.category && <Badge status="SUBMITTED" label={n.category} />}
                  <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
                    <small className="text-muted">{formatDateTime(n.createdAt || n.createdDate)}</small>
                    <button
                      className="btn btn-danger btn-sm"
                      onClick={(e) => handleDelete(e, id)}
                      title="Delete this notification"
                    >
                      Delete
                    </button>
                  </div>
                </div>
                <p>{n.message}</p>
                {isUnread(n) && (
                  <small className="text-muted" style={{ fontSize: 11 }}>Click to mark as read</small>
                )}
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
};

export default Notifications;
