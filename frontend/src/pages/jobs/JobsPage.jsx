import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import api from '../../services/api';

export default function JobsPage() {
  const [jobs, setJobs] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    api.get('/public/jobs')
      .then(res => setJobs(res.data.data.jobs || []))
      .catch(() => setError('Failed to load jobs'))
      .finally(() => setLoading(false));
  }, []);

  return (
    <div className="jobs-container">
      <div className="page-header">
        
        <h1 className="page-title">Explore Jobs</h1>
      </div>

      {loading && <div className="loading-spinner">Loading jobs...</div>}

      {error && <div className="error-message">{error}</div>}

      <div className="jobs-grid">
        {jobs.length === 0 && !loading && !error && (
          <div className="empty-state">
            
            <p>No jobs found.</p>
          </div>
        )}

        {jobs.map(job => (
          <div key={job.id} className="job-card">
            <h3>{job.title}</h3>
            <p className="job-company">{job.companyName}</p>
            <p className="job-location">{job.location}</p>
            <Link className="btn btn-primary" to={`/jobs/${job.id}`}>
              View Job
            </Link>
          </div>
        ))}
      </div>
    </div>
  );
}