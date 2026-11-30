import { Link, Outlet, useLocation } from 'react-router-dom';
import GradientASCII from '../components/background/gradientascii';
import { useState, useEffect } from 'react';

export default function AuthLayout() {
  const location = useLocation();
  const [prefersReducedMotion, setPrefersReducedMotion] = useState(false);
  const [webglError, setWebglError] = useState(false);

  useEffect(() => {
    const mediaQuery = window.matchMedia('(prefers-reduced-motion: reduce)');
    setPrefersReducedMotion(mediaQuery.matches);
    const handler = (e) => setPrefersReducedMotion(e.matches);
    mediaQuery.addEventListener('change', handler);
    return () => mediaQuery.removeEventListener('change', handler);
  }, []);

  return (
    <div className="min-vh-100 d-flex flex-column" style={{ background: '#0a0a0a' }}>
      <div className="position-fixed top-0 start-0 w-100 h-100 z-0" style={{ overflow: 'hidden' }}>
        {location.pathname !== '/' && !prefersReducedMotion && !webglError && (
          <GradientASCII
            colors={["#1e3fd8","#f6f8ff","#a5d8ff","#38bdf8"]}
            shape="horizon"
            characters=" =+xX0S8#@"
            cellSize={18}
            density={0.8}
            glyphOpacity={0.85}
            glow={0.2}
            depthOfField={0}
            flicker={0.2}
            softness={0.5}
            scale={1}
            flow={0.5}
            speed={1}
            gradientOpacity={0.9}
            grain={0.08}
            variation={0}
            mouseInteraction
            scrambleRadius={0.1}
            clickEffect="wave"
            intro
            lightMode={false}
          />
        )}
        {location.pathname !== '/' && (prefersReducedMotion || webglError) && (
          <div className="w-100 h-100" style={{ background: '#0a0a0a' }} />
        )}
      </div>

      <div className="position-relative z-1 flex-fill d-flex flex-column">
        {location.pathname !== '/login' && location.pathname !== '/' && (
          <header className="px-3 px-md-4 py-3 text-end">
            <Link to="/login" className="btn btn-link text-white-50 p-0">Back to sign in</Link>
          </header>
        )}

        <main className="flex-fill d-flex align-items-center justify-content-center p-3">
          <div className="w-100" style={{ maxWidth: 420 }}>
            <Outlet />
          </div>
        </main>

        <footer className="px-3 px-md-4 py-3 text-center text-white-50 small">
          <p className="mb-0">&copy; 2024 OMSeek. All rights reserved.</p>
        </footer>
      </div>
    </div>
  );
}