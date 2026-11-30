import { Link, useLocation } from 'react-router-dom';
import { useEffect, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import api from '../services/api';
import Logo from '../components/Logo';

export default function MainLayout({ children }) {
  const { user, logout } = useAuth();
  const location = useLocation();
  const [showProfileMenu, setShowProfileMenu] = useState(false);
  const [isMobile, setIsMobile] = useState(false);
  const [unreadMessages, setUnreadMessages] = useState(0);
  const [unreadNotifications, setUnreadNotifications] = useState(0);

  useEffect(() => {
    Promise.all([
      api.get('/user/conversations/unread-count'),
      api.get('/user/notifications/unread-count')
    ]).then(([messages, notifications]) => {
      setUnreadMessages(messages.data.data || 0);
      setUnreadNotifications(notifications.data.data || 0);
    }).catch(() => {});
  }, [location.pathname]);

  useEffect(() => {
    const checkMobile = () => setIsMobile(window.innerWidth < 992);
    checkMobile();
    window.addEventListener('resize', checkMobile);
    return () => window.removeEventListener('resize', checkMobile);
  }, []);

  const getDashboardRoute = () => {
    if (!user) return '/login';
    if (user.roles?.includes('ADMIN')) return '/admin/dashboard';
    if (user.roles?.includes('COMPANY_ADMIN')) return '/company/dashboard';
    if (user.roles?.includes('RECRUITER')) return '/recruiter/dashboard';
    return '/dashboard';
  };

  const handleLogout = async () => {
    await logout();
  };

  return (
    <div className="d-flex flex-column min-vh-100">
      <nav className="navbar navbar-expand-lg navbar-light bg-white border-bottom shadow-sm sticky-top" style={{ zIndex: 1030 }}>
        <div className="container-fluid px-3 px-md-4">
          <Link to={getDashboardRoute()} className="navbar-brand d-flex align-items-center gap-2 text-decoration-none">
            <Logo variant="nav" />
            <span className="fw-bold fs-5 text-primary d-none d-md-inline">OMSeek</span>
          </Link>

          <button className="navbar-toggler border-0" type="button" data-bs-toggle="collapse" data-bs-target="#navbarNav" aria-expanded="false" aria-label="Toggle navigation">
            <span className="navbar-toggler-icon"></span>
          </button>

          <div className="collapse navbar-collapse" id="navbarNav">
            <ul className="navbar-nav me-auto mb-2 mb-lg-0">
              <li className="nav-item">
                <Link to="/feed" className={`nav-link ${location.pathname === '/feed' ? 'active' : ''}`}>
                  <i className="fa fa-home me-1"></i> Home
                </Link>
              </li>
              <li className="nav-item">
                <Link to="/jobs" className={`nav-link ${location.pathname.startsWith('/jobs') ? 'active' : ''}`}>
                  <i className="fa fa-briefcase me-1"></i> Jobs
                </Link>
              </li>
              <li className="nav-item">
                <Link to="/network" className={`nav-link ${location.pathname === '/network' ? 'active' : ''}`}>
                  <i className="fa fa-users me-1"></i> Network
                </Link>
              </li>
              <li className="nav-item">
                <Link to="/messages" className={`nav-link position-relative ${location.pathname === '/messages' ? 'active' : ''}`}>
                  <i className="fa fa-comments me-1"></i> Messages{unreadMessages > 0 && <span className="badge rounded-pill bg-danger ms-1">{unreadMessages}</span>}
                </Link>
              </li>
              <li className="nav-item">
                <Link to="/notifications" className={`nav-link position-relative ${location.pathname === '/notifications' ? 'active' : ''}`}>
                  <i className="fa fa-bell me-1"></i> Notifications{unreadNotifications > 0 && <span className="badge rounded-pill bg-danger ms-1">{unreadNotifications}</span>}
                </Link>
              </li>
            </ul>

            <div className="d-flex align-items-center gap-2">
              <Link to="/search" className="btn btn-outline-primary d-none d-md-inline-flex align-items-center gap-2 px-4" style={{ minWidth: 190, minHeight: 42 }}>
                <i className="fa fa-search"></i> Search
              </Link>

              <div className="dropdown">
                <button className="btn btn-link text-dark p-0 d-flex align-items-center gap-2" type="button" data-bs-toggle="dropdown" aria-expanded="false" onClick={() => setShowProfileMenu(true)}>
                  {user?.profilePictureUrl ? (
                    <img src={user.profilePictureUrl} alt="" className="rounded-circle" style={{ width: 32, height: 32 }} />
                  ) : (
                    <div className="rounded-circle bg-primary text-white d-flex align-items-center justify-content-center" style={{ width: 32, height: 32 }}>
                      {user?.fullName?.charAt(0).toUpperCase()}
                    </div>
                  )}
                  <span className="d-none d-md-inline fw-medium">{user?.fullName}</span>
                </button>
                <ul className="dropdown-menu dropdown-menu-end shadow-sm border-0">
                  <li><h6 className="dropdown-header">{user?.fullName}</h6></li>
                  <li><span className="dropdown-item-text text-muted small">{user?.email}</span></li>
                  <li><hr className="dropdown-divider" /></li>
                  <li>
                    <Link to="/profile" className="dropdown-item d-flex align-items-center gap-2" onClick={() => setShowProfileMenu(false)}>
                      <i className="fa fa-user"></i> Profile
                    </Link>
                  </li>
                  <li>
                    <Link to="/settings" className="dropdown-item d-flex align-items-center gap-2" onClick={() => setShowProfileMenu(false)}>
                      <i className="fa fa-cog"></i> Settings
                    </Link>
                  </li>
                  <li>
                    <Link to={getDashboardRoute()} className="dropdown-item d-flex align-items-center gap-2" onClick={() => setShowProfileMenu(false)}>
                      <i className="fa fa-tachometer-alt"></i> Dashboard
                    </Link>
                  </li>
                  {user?.roles?.includes('COMPANY_ADMIN') && (
                    <li>
                      <Link to="/company/dashboard" className="dropdown-item d-flex align-items-center gap-2" onClick={() => setShowProfileMenu(false)}>
                        <i className="fa fa-building"></i> Company Dashboard
                      </Link>
                    </li>
                  )}
                  {user?.roles?.includes('RECRUITER') && (
                    <li>
                      <Link to="/recruiter/dashboard" className="dropdown-item d-flex align-items-center gap-2" onClick={() => setShowProfileMenu(false)}>
                        <i className="fa fa-user-tie"></i> Recruiter Dashboard
                      </Link>
                    </li>
                  )}
                  {user?.roles?.includes('ADMIN') && (
                    <li>
                      <Link to="/admin/dashboard" className="dropdown-item d-flex align-items-center gap-2" onClick={() => setShowProfileMenu(false)}>
                        <i className="fa fa-shield-alt"></i> Admin Dashboard
                      </Link>
                    </li>
                  )}
                  <li><hr className="dropdown-divider" /></li>
                  <li>
                    <button className="dropdown-item d-flex align-items-center gap-2 text-danger" onClick={handleLogout}>
                      <i className="fa fa-sign-out-alt"></i> Logout
                    </button>
                  </li>
                </ul>
              </div>
            </div>
          </div>
        </div>
      </nav>

      <div className="d-md-none border-top bg-white position-fixed bottom-0 start-0 end-0" style={{ zIndex: 1030 }}>
        <div className="d-flex justify-content-around py-2">
          <Link to="/feed" className={`nav-link text-center ${location.pathname === '/feed' ? 'text-primary' : 'text-muted'}`}>
            <i className="fa fa-home fa-lg d-block"></i>
            <small>Home</small>
          </Link>
          <Link to="/jobs" className={`nav-link text-center ${location.pathname.startsWith('/jobs') ? 'text-primary' : 'text-muted'}`}>
            <i className="fa fa-briefcase fa-lg d-block"></i>
            <small>Jobs</small>
          </Link>
          <Link to="/network" className={`nav-link text-center ${location.pathname === '/network' ? 'text-primary' : 'text-muted'}`}>
            <i className="fa fa-users fa-lg d-block"></i>
            <small>Network</small>
          </Link>
          <Link to="/messages" className={`nav-link text-center position-relative ${location.pathname === '/messages' ? 'text-primary' : 'text-muted'}`}>
            <i className="fa fa-comments fa-lg d-block"></i>
            <small>Messages</small>
          </Link>
          <Link to="/notifications" className={`nav-link text-center ${location.pathname === '/notifications' ? 'text-primary' : 'text-muted'}`}>
            <i className="fa fa-bell fa-lg d-block"></i>
            <small>Alerts</small>
          </Link>
        </div>
      </div>

      <main className="flex-fill pt-4 pb-4">
        <div className="container-fluid px-3 px-md-4">
          {children}
        </div>
      </main>
    </div>
  );
}