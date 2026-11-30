import { useState, useEffect } from 'react';
import { useSearchParams, useNavigate } from 'react-router-dom';
import api from '../../services/api';

export default function VerifyEmailPage() {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const email = searchParams.get('email') || '';
  const token = searchParams.get('token') || '';
  const [status, setStatus] = useState('idle');
  const [message, setMessage] = useState('');
  const [loading, setLoading] = useState(false);
  const [resendLoading, setResendLoading] = useState(false);

  useEffect(() => {
    if (token) {
      verifyEmail(token);
    }
  }, [token]);

  const verifyEmail = async (verificationToken) => {
    setLoading(true);
    try {
      await api.post('/auth/verify-email', { token: verificationToken });
      setStatus('success');
      setMessage('Email verified successfully! You can now sign in.');
    } catch (err) {
      setStatus('error');
      setMessage(err.response?.data?.message || 'Verification failed. The link may be expired or invalid.');
    } finally {
      setLoading(false);
    }
  };

  const handleResend = async () => {
    if (!email) return;
    setResendLoading(true);
    try {
      await api.post('/auth/resend-verification', { email });
      setMessage('Verification email sent. Please check your inbox.');
    } catch (err) {
      setMessage(err.response?.data?.message || 'Failed to send verification email');
    } finally {
      setResendLoading(false);
    }
  };

  if (loading) {
    return (
      <div className="card border-0 shadow-lg" style={{ background: 'rgba(255,255,255,0.95)', backdropFilter: 'blur(10px)' }}>
        <div className="card-body p-4 p-md-5 text-center">
          
          <div className="spinner-border text-primary mt-3" role="status" style={{ width: '3rem', height: '3rem' }}></div>
          <p className="text-muted mt-3">Verifying your email...</p>
        </div>
      </div>
    );
  }

  return (
    <div className="card border-0 shadow-lg" style={{ background: 'rgba(255,255,255,0.95)', backdropFilter: 'blur(10px)' }}>
      <div className="card-body p-4 p-md-5">
        <div className="text-center mb-4">
          
          <h2 className="mt-3 fw-bold">Verify your email</h2>
        </div>

        <div className={`alert ${status === 'success' ? 'alert-success' : status === 'error' ? 'alert-danger' : 'alert-info'} text-center`} role="alert">
          {message || 'Enter the verification code sent to your email, or click the link in the email.'}
        </div>

        {token && status !== 'success' && (
          <form onSubmit={(e) => { e.preventDefault(); verifyEmail(token); }} noValidate>
            <div className="mb-4">
              <label htmlFor="token" className="form-label fw-medium">Verification code</label>
              <input
                type="text"
                id="token"
                className="form-control form-control-lg text-center"
                value={token}
                onChange={(e) => {}}
                placeholder="Enter 6-digit code"
                maxLength={6}
                autoComplete="one-time-code"
                required
              />
              <div className="form-text">Or click the link in the email we sent to <strong>{email}</strong></div>
            </div>

            <button type="submit" className="btn btn-primary btn-lg w-100 mb-3" disabled={loading}>
              {loading ? 'Verifying...' : 'Verify email'}
            </button>
          </form>
        )}

        <div className="text-center">
          <button type="button" className="btn btn-link" onClick={handleResend} disabled={resendLoading || !email}>
            {resendLoading ? 'Sending...' : 'Resend verification email'}
          </button>
        </div>

        <div className="text-center mt-3">
          <p className="text-muted mb-0">Back to <Link to="/login" className="fw-medium">sign in</Link></p>
        </div>
      </div>
    </div>
  );
}