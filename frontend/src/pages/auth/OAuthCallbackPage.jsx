import { useEffect, useRef, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import LoadingScreen from '../../components/LoadingScreen';
import api from '../../services/api';

export default function OAuthCallbackPage() {
  const location = useLocation();
  const navigate = useNavigate();
  const { completeExternalLogin } = useAuth();
  const [error, setError] = useState('');
  const started = useRef(false);

  useEffect(() => {
    if (started.current) return;
    started.current = true;
    const params = new URLSearchParams(location.hash.replace(/^#/, ''));
    const accessToken = params.get('accessToken');
    const csrfToken = params.get('csrfToken');
    const dashboardRoute = params.get('dashboardRoute') || '/dashboard';
    const requiresRoleSelection = params.get('requiresRoleSelection') === 'true';

    if (!accessToken || !csrfToken) {
      navigate('/login?error=google_auth_failed', { replace: true });
      return;
    }

    (async () => {
      try {
        sessionStorage.setItem('accessToken', accessToken);
        sessionStorage.setItem('csrfToken', csrfToken);
        const response = await api.get('/auth/me');
        await completeExternalLogin(response.data.data);
        window.history.replaceState({}, document.title, '/oauth2/callback');
        navigate(requiresRoleSelection ? '/role-selection' : dashboardRoute, { replace: true });
      } catch (callbackError) {
        sessionStorage.clear();
        setError(callbackError.response?.data?.message || 'Google sign-in could not be completed. Please try again.');
      }
    })();
  }, [completeExternalLogin, navigate, location.hash]);

  return error
    ? <div className="alert alert-danger" role="alert">{error}<button className="btn btn-link" onClick={() => navigate('/login', { replace: true })}>Return to sign in</button></div>
    : <LoadingScreen />;
}
