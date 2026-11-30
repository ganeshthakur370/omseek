import { useState, useEffect } from 'react';
import { useSearchParams, useNavigate } from 'react-router-dom';
import api from '../../services/api';

export default function ResetPasswordPage() {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const token = searchParams.get('token') || '';
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [success, setSuccess] = useState(false);
  const [tokenValid, setTokenValid] = useState(null);

  useEffect(() => {
    if (token) {
      validateToken(token);
    }
  }, [token]);

  const validateToken = async (resetToken) => {
    try {
      await api.post('/auth/validate-reset-token', { token: resetToken });
      setTokenValid(true);
    } catch (err) {
      setTokenValid(false);
      setError(err.response?.data?.message || 'Invalid or expired reset link');
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');

    if (password.length < 10) {
      setError('Password must be at least 10 characters');
      return;
    }
    if (password !== confirmPassword) {
      setError('Passwords do not match');
      return;
    }

    setLoading(true);
    try {
      await api.post('/auth/reset-password', { token, password });
      setSuccess(true);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to reset password');
    } finally {
      setLoading(false);
    }
  };

  if (tokenValid === null) {
    return (
      <div className="card border-0 shadow-lg" style={{ background: 'rgba(255,255,255,0.95)', backdropFilter: 'blur(10px)' }}>
        <div className="card-body p-4 p-md-5 text-center">
          
          <div className="spinner-border text-primary mt-3" role="status" style={{ width: '3rem', height: '3rem' }}></div>
          <p className="text-muted mt-3">Validating reset link...</p>
        </div>
      </div>
    );
  }

  if (tokenValid === false) {
    return (
      <div className="card border-0 shadow-lg" style={{ background: 'rgba(255,255,255,0.95)', backdropFilter: 'blur(10px)' }}>
        <div className="card-body p-4 p-md-5 text-center">
          
          <i className="fa fa-exclamation-triangle text-warning fa-3x mt-3"></i>
          <h3 className="mt-3">Invalid reset link</h3>
          <p className="text-muted">{error || 'This password reset link is invalid or has expired.'}</p>
          <Link to="/forgot-password" className="btn btn-primary mt-3">Request a new link</Link>
        </div>
      </div>
    );
  }

  if (success) {
    return (
      <div className="card border-0 shadow-lg" style={{ background: 'rgba(255,255,255,0.95)', backdropFilter: 'blur(10px)' }}>
        <div className="card-body p-4 p-md-5 text-center">
          
          <i className="fa fa-check-circle text-success fa-3x mt-3"></i>
          <h3 className="mt-3">Password reset successful</h3>
          <p className="text-muted">Your password has been updated. You can now sign in with your new password.</p>
          <Link to="/login" className="btn btn-primary mt-3">Sign in</Link>
        </div>
      </div>
    );
  }

  return (
    <div className="card border-0 shadow-lg" style={{ background: 'rgba(255,255,255,0.95)', backdropFilter: 'blur(10px)' }}>
      <div className="card-body p-4 p-md-5">
        <div className="text-center mb-4">
          
          <h2 className="mt-3 fw-bold">Reset password</h2>
          <p className="text-muted">Enter your new password</p>
        </div>

        {error && (
          <div className="alert alert-danger alert-dismissible fade show" role="alert">
            {error}
            <button type="button" className="btn-close" data-bs-dismiss="alert"></button>
          </div>
        )}

        <form onSubmit={handleSubmit} noValidate>
          <div className="mb-3">
            <label htmlFor="password" className="form-label fw-medium">New password</label>
            <div className="input-group">
              <input
                type={showPassword ? 'text' : 'password'}
                id="password"
                className="form-control form-control-lg"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                required
                autoComplete="new-password"
                placeholder="At least 10 characters"
                minLength={10}
              />
              <button type="button" className="btn btn-outline-secondary" onClick={() => setShowPassword(!showPassword)}>
                <i className={showPassword ? 'fa fa-eye-slash' : 'fa fa-eye'}></i>
              </button>
            </div>
            <div className="form-text">Minimum 10 characters. Avoid common passwords.</div>
          </div>

          <div className="mb-4">
            <label htmlFor="confirmPassword" className="form-label fw-medium">Confirm new password</label>
            <input
              type={showPassword ? 'text' : 'password'}
              id="confirmPassword"
              className="form-control form-control-lg"
              value={confirmPassword}
              onChange={(e) => setConfirmPassword(e.target.value)}
              required
              autoComplete="new-password"
              placeholder="Confirm your password"
            />
          </div>

          <button type="submit" className="btn btn-primary btn-lg w-100 mb-3" disabled={loading}>
            {loading ? 'Resetting...' : 'Reset password'}
          </button>
        </form>

        <div className="text-center">
          <p className="text-muted mb-0">Back to <Link to="/login" className="fw-medium">sign in</Link></p>
        </div>
      </div>
    </div>
  );
}