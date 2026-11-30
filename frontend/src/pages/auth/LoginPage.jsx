import { useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';

export default function LoginPage() {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const { login } = useAuth();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [rememberMe, setRememberMe] = useState(false);
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setLoading(true);

    try {
      const result = await login({ email, password, rememberMe });
      if (result.requiresRoleSelection) {
        navigate('/role-selection', { replace: true });
      } else {
        navigate(result.dashboardRoute || '/dashboard', { replace: true });
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Email or password is wrong');
    } finally {
      setLoading(false);
    }
  };

  const handleGoogleLogin = () => {
    window.location.assign('/om/v1/auth/google');
  };

  const oauthError = searchParams.get('error');
  const oauthErrorMessage = oauthError === 'google_email_not_verified'
    ? 'Google did not confirm a verified email address for this account.'
    : oauthError === 'account_blocked'
      ? 'This account is blocked or suspended. Contact the administrator.'
      : oauthError === 'google_auth_failed'
        ? 'Google sign-in could not be completed. Please try again.'
        : '';

  return (
    <div className="card border-0 shadow-lg" style={{ background: 'rgba(255,255,255,0.95)', backdropFilter: 'blur(10px)' }}>
      <div className="card-body p-4 p-md-5">
        <div className="text-center mb-4">
          <div className="fw-bold fs-3 text-primary">OMSeek</div>
          <h2 className="mt-3 fw-bold">Welcome back</h2>
          <p className="text-muted">Sign in to your OMSeek account</p>
        </div>

        {searchParams.get('registered') && <div className="alert alert-success" role="status">Your account was created. Sign in with the email and password you registered.</div>}
        {oauthErrorMessage && <div className="alert alert-danger" role="alert">{oauthErrorMessage}</div>}

        {error && (
          <div className="alert alert-danger alert-dismissible fade show" role="alert">
            {error}
            <button type="button" className="btn-close" data-bs-dismiss="alert"></button>
          </div>
        )}

        <form onSubmit={handleSubmit} noValidate>
          <div className="mb-3">
            <label htmlFor="email" className="form-label fw-medium">Email address</label>
            <input
              type="email"
              id="email"
              className="form-control form-control-lg"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              required
              autoComplete="email"
              placeholder="you@example.com"
            />
          </div>

          <div className="mb-3">
            <div className="d-flex justify-content-between align-items-center mb-1">
              <label htmlFor="password" className="form-label fw-medium mb-0">Password</label>
              <Link to="/forgot-password" className="text-decoration-none small">Forgot password?</Link>
            </div>
            <div className="input-group">
              <input
                type={showPassword ? 'text' : 'password'}
                id="password"
                className="form-control form-control-lg"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                required
                autoComplete="current-password"
                placeholder="Enter your password"
              />
              <button type="button" className="btn btn-outline-secondary" onClick={() => setShowPassword(!showPassword)}>
                <i className={showPassword ? 'fa fa-eye-slash' : 'fa fa-eye'}></i>
              </button>
            </div>
          </div>

          <div className="mb-4 d-flex align-items-center justify-content-between">
            <div className="form-check">
              <input
                type="checkbox"
                id="rememberMe"
                className="form-check-input"
                checked={rememberMe}
                onChange={(e) => setRememberMe(e.target.checked)}
              />
              <label htmlFor="rememberMe" className="form-check-label small">Remember me</label>
            </div>
          </div>

          <button type="submit" className="btn btn-primary btn-lg w-100 mb-3" disabled={loading}>
            {loading ? (
              <span className="d-flex align-items-center justify-content-center gap-2">
                <span className="spinner-border spinner-border-sm" role="status"></span>
                Signing in...
              </span>
            ) : (
              'Sign in'
            )}
          </button>
        </form>

        <div className="text-center">
          <p className="text-muted mb-0">Don't have an account?{' '}
            <Link to="/register/candidate" className="fw-medium">Join as a candidate</Link>
          </p>
          <p className="text-muted mb-0">Recruiter? <Link to="/register/recruiter" className="fw-medium">Register here</Link></p>
          <p className="text-muted mb-0">Company? <Link to="/register/company" className="fw-medium">Register here</Link></p>
        </div>

        <div className="mt-4 text-center">
          <div className="d-flex align-items-center my-3">
            <div className="flex-grow-1 border-top border-secondary"></div>
            <span className="px-3 text-muted small">Or continue with</span>
            <div className="flex-grow-1 border-top border-secondary"></div>
          </div>
          <button type="button" className="btn btn-outline-secondary w-100 d-flex align-items-center justify-content-center gap-2" onClick={handleGoogleLogin}>
            <svg width="20" height="20" viewBox="0 0 24 24">
              <path fill="#4285F4" d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z"/>
              <path fill="#34A853" d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z"/>
              <path fill="#FBBC05" d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.93l2.85-2.22.81-.62z"/>
              <path fill="#EA4335" d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53z"/>
            </svg>
            <span>Google</span>
          </button>
        </div>
      </div>
    </div>
  );
}