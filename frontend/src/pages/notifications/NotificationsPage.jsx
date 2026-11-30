import { useCallback, useEffect, useState } from 'react';
import api from '../../services/api';

export default function NotificationsPage() {
  const [notifications, setNotifications] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadNotifications = useCallback(async () => {
    try {
      const response = await api.get('/user/notifications');
      setNotifications(response.data.data?.notifications || []);
      setError('');
    } catch {
      setError('Could not load notifications. Please sign in again and retry.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { loadNotifications(); }, [loadNotifications]);

  const markAllRead = async () => {
    try {
      await api.patch('/user/notifications/read-all');
      setNotifications(items => items.map(item => ({ ...item, read: true })));
    } catch {
      setError('Could not mark notifications as read.');
    }
  };

  const markRead = async (notification) => {
    if (notification.read) return;
    try {
      await api.patch(`/user/notifications/${notification.id}/read`);
      setNotifications(items => items.map(item => item.id === notification.id ? { ...item, read: true } : item));
    } catch {
      setError('Could not mark this notification as read.');
    }
  };

  return (
    <section className="container py-4">
      <div className="d-flex justify-content-between align-items-center mb-4">
        <h1 className="h3 mb-0">Notifications</h1>
        <button type="button" className="btn btn-outline-primary" onClick={markAllRead} disabled={!notifications.some(item => !item.read)}>Mark all read</button>
      </div>
      {error && <div className="alert alert-danger">{error}</div>}
      {loading && <div className="py-4 text-center">Loading notifications…</div>}
      {!loading && !error && notifications.length === 0 && <div className="alert alert-light border">You’re all caught up. New messages, connections, and account activity will appear here.</div>}
      <div className="list-group">
        {notifications.map(notification => (
          <button key={notification.id} type="button" className={`list-group-item list-group-item-action ${notification.read ? '' : 'list-group-item-primary'}`} onClick={() => markRead(notification)}>
            <div className="d-flex justify-content-between gap-3">
              <strong>{notification.title || notification.type}</strong>
              <small className="text-nowrap">{notification.createdAt ? new Date(notification.createdAt).toLocaleString() : ''}</small>
            </div>
            <div>{notification.body}</div>
            {!notification.read && <small className="text-primary">Unread · click to mark read</small>}
          </button>
        ))}
      </div>
    </section>
  );
}
