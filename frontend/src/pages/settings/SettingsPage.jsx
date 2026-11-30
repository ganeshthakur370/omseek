import { useState, useEffect } from 'react';

export default function SettingsPage() {
  const [settings, setSettings] = useState({ notifications: true, emailUpdates: true, profileVisibility: 'public' });
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    setLoading(false);
  }, []);

  return (
    <div className="application-container">
      <div className="page-header">
        
        <h1 className="page-title">Settings</h1>
      </div>

      {loading && <div className="loading-spinner">Loading settings...</div>}

      {!loading && (
        <div className="profile-content">
          <p className="text-muted">These preferences are currently stored in this page only and are not saved to your account.</p>
          <h3>Account Settings</h3>
          <div className="form-group" style={{ marginBottom: '1rem' }}>
            <label style={{ display: 'block', marginBottom: '0.5rem', fontWeight: '600' }}>Notifications</label>
            <input
              type="checkbox"
              checked={settings.notifications}
              onChange={(e) => setSettings({ ...settings, notifications: e.target.checked })}
              style={{ marginRight: '0.5rem' }}
            />
          </div>
          <div className="form-group" style={{ marginBottom: '1rem' }}>
            <label style={{ display: 'block', marginBottom: '0.5rem', fontWeight: '600' }}>Email Updates</label>
            <input
              type="checkbox"
              checked={settings.emailUpdates}
              onChange={(e) => setSettings({ ...settings, emailUpdates: e.target.checked })}
              style={{ marginRight: '0.5rem' }}
            />
          </div>
          <div className="form-group">
            <label style={{ display: 'block', marginBottom: '0.5rem', fontWeight: '600' }}>Profile Visibility</label>
            <select
              value={settings.profileVisibility}
              onChange={(e) => setSettings({ ...settings, profileVisibility: e.target.value })}
              className="form-select"
            >
              <option value="public">Public</option>
              <option value="connections">Connections Only</option>
              <option value="private">Private</option>
            </select>
          </div>
        </div>
      )}
    </div>
  );
}