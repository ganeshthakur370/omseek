import { useState, useEffect } from 'react';
import { useAuth } from '../context/AuthContext';
import api from '../services/api';
import Logo from '../components/Logo';
import ProfileAvatar from '../components/ProfileAvatar';
import { Link } from 'react-router-dom';

export default function DashboardPage() {
  const { user, logout } = useAuth();
  const [dashboardData, setDashboardData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [connectionsCount, setConnectionsCount] = useState(0);

  useEffect(() => {
    if (!user) return;
    Promise.allSettled([api.get('/user/dashboard/candidate'), api.get('/user/connections')])
      .then(([dashboard, connections]) => {
        if (dashboard.status === 'fulfilled') setDashboardData(dashboard.value.data.data);
        else setError(dashboard.reason.response?.data?.message || 'Unable to load dashboard statistics.');
        if (connections.status === 'fulfilled') setConnectionsCount(connections.value.data.data?.totalElements || 0);
      })
      .finally(() => setLoading(false));
  }, [user]);

  if (loading) return <div className="d-flex justify-content-center py-5"><Logo variant="splash" /></div>;

  return (
    <div className="dashboard-container">
      <div className="om-dashboard-heading"><div className="d-flex align-items-center gap-3"><ProfileAvatar imageId={user?.profilePictureId} imageUrl={user?.profilePictureUrl} name={user?.fullName} size={76} /><div><span className="text-muted">Your professional profile</span><h1 className="mb-1">Welcome, {user?.fullName}</h1><span className="text-muted"><i className="fa fa-user-friends me-1" />{connectionsCount} connections</span></div></div><Link className="btn btn-outline-primary" to="/profile"><i className="fa fa-user-edit me-2" />Edit profile</Link></div>
      {error && <div className="error-message">{error}</div>}
      {dashboardData && (
        <div className="dashboard-content">
          <div className="dashboard-grid">
            <div className="dashboard-card"><h3>Profile Completion</h3><p>{dashboardData.profileCompletion || 0}%</p></div>
            <div className="dashboard-card"><h3>Active Applications</h3><p>{dashboardData.activeApplications || 0}</p></div>
            <div className="dashboard-card"><h3>Saved Jobs</h3><p>{dashboardData.savedJobs || 0}</p></div>
            <div className="dashboard-card"><h3>Profile Views</h3><p>{dashboardData.profileViews || 0}</p></div>
            <div className="dashboard-card"><h3>Connection Requests</h3><p>{dashboardData.connectionRequests || 0}</p></div>
          </div>
        </div>
      )}
    </div>
  );
}
