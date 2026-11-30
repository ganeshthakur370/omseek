import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import api from '../../services/api';

const roleLabels = {
  CANDIDATE: { label: 'Candidate', icon: 'fa-user', desc: 'Find jobs, build your profile, grow your network' },
  RECRUITER: { label: 'Recruiter', icon: 'fa-user-tie', desc: 'Post jobs, manage applications, hire talent' },
  COMPANY_ADMIN: { label: 'Company Admin', icon: 'fa-building', desc: 'Manage company profile, recruiters, and jobs' },
  ADMIN: { label: 'Administrator', icon: 'fa-shield-alt', desc: 'Platform administration and moderation' }
};

export default function RoleSelectionPage() {
  const navigate = useNavigate();
  const { user, updateUser } = useAuth();
  const [selectedRole, setSelectedRole] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!user || !user.roles || user.roles.length === 0) {
      navigate('/dashboard', { replace: true });
    } else if (user.roles.length === 1) {
      setSelectedRole(user.roles[0]);
    }
  }, [user, navigate]);

  const handleContinue = async () => {
    if (!selectedRole) {
      setError('Please select a role');
      return;
    }

    if (!user.roles.includes(selectedRole)) {
      setError('Invalid role selection');
      return;
    }

    setLoading(true);
    setError('');

    try {
      const response = await api.post('/auth/select-role', { role: selectedRole });
      const { accessToken, csrfToken, dashboardRoute } = response.data.data;
      updateUser({ activeRole: selectedRole });
      sessionStorage.setItem('accessToken', accessToken);
      sessionStorage.setItem('csrfToken', csrfToken);
      navigate(dashboardRoute || '/dashboard', { replace: true });
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to select role');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="card border-0 shadow-lg" style={{ background: 'rgba(255,255,255,0.95)', backdropFilter: 'blur(10px)' }}>
      <div className="card-body p-4 p-md-5">
        <div className="text-center mb-4">
          
          <h2 className="mt-3 fw-bold">Select your role</h2>
          <p className="text-muted">You have access to multiple roles. Choose how you want to continue.</p>
        </div>

        {error && (
          <div className="alert alert-danger alert-dismissible fade show" role="alert">
            {error}
            <button type="button" className="btn-close" data-bs-dismiss="alert"></button>
          </div>
        )}

        <div className="row g-3 mb-4">
          {user.roles.map(role => {
            const info = roleLabels[role] || { label: role, icon: 'fa-user', desc: '' };
            return (
              <div key={role} className="col-12 col-md-6 col-lg-3">
                <button
                  type="button"
                  className={`role-card h-100 p-4 text-start border-2 ${selectedRole === role ? 'border-primary bg-primary-subtle' : 'border-secondary-subtle hover-border-primary'}`}
                  onClick={() => setSelectedRole(role)}
                >
                  <div className="d-flex align-items-center gap-3 mb-2">
                    <div className={`bg-${selectedRole === role ? 'primary' : 'light'} text-${selectedRole === role ? 'white' : 'dark'} rounded-circle d-flex align-items-center justify-content-center`} style={{ width: 48, height: 48 }}>
                      <i className={`fa ${info.icon} fa-lg`}></i>
                    </div>
                    <span className="fw-bold fs-5">{info.label}</span>
                  </div>
                  <p className="text-muted small mb-0">{info.desc}</p>
                </button>
              </div>
            );
          })}
        </div>

        <button
          type="button"
          className="btn btn-primary btn-lg w-100"
          onClick={handleContinue}
          disabled={loading || !selectedRole}
        >
          {loading ? 'Continuing...' : 'Continue'}
        </button>

        <div className="text-center mt-3">
          <p className="text-muted small mb-0">Logged in as <strong>{user.fullName}</strong> ({user.email})</p>
        </div>
      </div>
    </div>
  );
}