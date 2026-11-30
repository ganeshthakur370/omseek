import { useState, useEffect } from 'react';
import api from '../../services/api';
import { Link } from 'react-router-dom';

export default function ApplicationsPage() {
  const [applications, setApplications] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    api.get('/user/applications', { params: { page: 0, size: 50 } })
      .then(res => setApplications(res.data.data?.applications || []))
      .catch(() => setError('Failed to load applications'))
      .finally(() => setLoading(false));
  }, []);

  return (
    <div className="application-container">
      <div className="page-header">
        
        <h1 className="page-title">My Applications</h1>
      </div>

      {loading && <div className="loading-spinner">Loading applications...</div>}

      {error && <div className="error-message">{error}</div>}

      {applications.length === 0 && !loading && !error && (
        <div className="empty-state">
          
          <p>No applications yet.</p>
          <button className="btn btn-outline" onClick={() => window.location.href = '/jobs'}>
            Browse Jobs
          </button>
        </div>
      )}

      <div className="jobs-grid">
        {applications.map(app => (
          <article key={app.id} className="om-panel">
            <div className="d-flex justify-content-between align-items-start gap-2"><div><h2 className="h5 mb-1">{app.jobTitle || `Job ${app.jobId}`}</h2><p className="text-muted mb-2">Applied {app.appliedAt ? new Date(app.appliedAt).toLocaleDateString() : ''}</p></div><span className="badge text-bg-light">{app.status}</span></div>
            {app.resumeFileId && <span className="small text-success"><i className="fa fa-file-pdf me-1" />CV attached</span>}
            <div className="mt-2"><Link to={`/jobs/${app.jobId}`} className="btn btn-sm btn-outline-primary">View job</Link></div>
          </article>
        ))}
      </div>
    </div>
  );
}