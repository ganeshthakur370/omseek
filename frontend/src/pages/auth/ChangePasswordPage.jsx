import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import api from '../../services/api';

export default function ChangePasswordPage() {
  const navigate = useNavigate();
  const { user } = useAuth();
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showCurrent, setShowCurrent] = useState(false);
  const [showNew, setShowNew] = useState(false);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [success, setSuccess] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');

    if (newPassword.length < 10) {
      setError('New password must be at least 10 characters');
      return;
    }
    if (newPassword !== confirmPassword) {
      setError('Passwords do not match');
      return;
    }
    if (currentPassword === newPassword) {
      setError('New password must be different from current password');
      return;
    }

    setLoading(true);
    try {
      await api.post('/auth/change-password', { currentPassword, newPassword });
      setSuccess(true);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to change password');
    } finally {
      setLoading(false);
    }
  };

  if (success) {
    return (
      <div className="card border-0 shadow-lg" style={{ background: 'rgba(255,255,255,0.95)', backdropFilter: 'blur(10px)' }}>
        <div className="card-body p-4 p-md-5 text-center">
          
          <i className="fa fa-check-circle text-success fa-3x mt-3"></i>
          <h3 className="mt-3">Password changed successfully</h3>
          <p className="text-muted">Your password has been updated. All other sessions have been logged out.</p>
          <button className="btn btn-primary mt-3" onClick={() => navigate('/dashboard', { replace: true })}>Continue to dashboard</button>
        </div>
      </div>
    );
  }

  return (
    <div className="card border-0 shadow-lg" style={{ background: 'rgba(255,255,255,0.95)', backdropFilter: 'blur(10px)' }}>
      <div className="card-body p-4 p-md-5">
        <div className="text-center mb-4">
          
          <h2 className="mt-3 fw-bold">Change password</h2>
          <p className="text-muted">You must change your password before continuing</p>
        </div>

        {error && (
          <div className="alert alert-danger alert-dismissible fade show" role="alert">
            {error}
            <button type="button" className="btn-close" data-bs-dismiss="alert"></button>
          </div>
        )}

        <form onSubmit={handleSubmit} noValidate>
          <div className="mb-3">
            <label htmlFor="currentPassword" className="form-label fw-medium">Current password</label>
            <div className="input-group">
              <input
                type={showCurrent ? 'text' : 'password'}
                id="currentPassword"
                className="form-control form-control-lg"
                value={currentPassword}
                onChange={(e) => setCurrentPassword(e.target.value)}
                required
                autoComplete="current-password"
              />
              <button type="button" className="btn btn-outline-secondary" onClick={() => setShowCurrent(!showCurrent)}>
                <i className={showCurrent ? 'fa fa-eye-slash' : 'fa fa-eye'}></i>
              </button>
            </div>
          </div>

          <div className="mb-3">
            <label htmlFor="newPassword" className="form-label fw-medium">New password</label>
            <div className="input-group">
              <input
                type={showNew ? 'text' : 'password'}
                id="newPassword"
                className="form-control form-control-lg"
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
                required
                autoComplete="new-password"
                minLength={10}
              />
              <button type="button" className="btn btn-outline-secondary" onClick={() => setShowNew(!showNew)}>
                <i className={showNew ? 'fa fa-eye-slash' : 'fa fa-eye'}></i>
              </button>
            </div>
            <div className="form-text">Minimum 10 characters. Avoid common passwords.</div>
          </div>

          <div className="mb-4">
            <label htmlFor="confirmPassword" className="form-label fw-medium">Confirm new password</label>
            <input
              type={showNew ? 'text' : 'password'}
              id="confirmPassword"
              className="form-control form-control-lg"
              value={confirmPassword}
              onChange={(e) => setConfirmPassword(e.target.value)}
              required
              autoComplete="new-password"
            />
          </div>

          <button type="submit" className="btn btn-primary btn-lg w-100 mb-3" disabled={loading}>
            {loading ? 'Changing...' : 'Change password'}
          </button>
        </form>
      </div>
    </div>
  );
}