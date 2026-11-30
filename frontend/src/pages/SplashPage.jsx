import { useEffect, useRef } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import SplashAnimation from './auth/SplashAnimation';

export default function SplashPage() {
  const navigate = useNavigate();
  const { user, loading } = useAuth();
  const timerRef = useRef(null);

  useEffect(() => {
    if (loading) return;
    if (user) {
      navigate('/dashboard', { replace: true });
      return;
    }

    timerRef.current = window.setTimeout(() => {
      navigate('/login', { replace: true });
    }, 10000);

    return () => {
      if (timerRef.current) window.clearTimeout(timerRef.current);
    };
  }, [loading, user, navigate]);

  return (
    <main className="omseek-splash min-vh-100 d-flex flex-column justify-content-center align-items-center position-relative" aria-label="OMSeek intro">
      <SplashAnimation />
      <p className="mt-5 fs-5 fw-light text-white-50">Professional networking and recruitment</p>
      {!loading && <button className="btn btn-link text-white-50 mt-2" onClick={() => navigate('/login', { replace: true })}>Continue to sign in</button>}
    </main>
  );
}