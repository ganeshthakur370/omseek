import { useState, useEffect } from 'react';
import { useAuth } from '../../context/AuthContext';
import api from '../../services/api';

export default function InterviewPage() {
  const { user } = useAuth();
  const [interviews, setInterviews] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!user) {
      setLoading(false);
      return;
    }
    api.get('/interviews')
      .then(res => setInterviews(res.data.data || []))
      .catch(() => setError('Failed to load interviews'))
      .finally(() => setLoading(false));
  }, [user]);

  return (
    <div className="interview-container">
      <div className="page-header">
        
        <h1 className="page-title">Interviews</h1>
      </div>

      {loading && <div className="loading-spinner">Loading interviews...</div>}

      {error && <div className="error-message">{error}</div>}

      {interviews.length === 0 && !loading && !error && (
        <div className="empty-state">
          
          <p>No interviews scheduled yet.</p>
        </div>
      )}

      <div className="network-grid">
        {interviews.map(int => (
          <div key={int.id} className="network-card">
            <div className="result-item">
              <div className="result-type">{int.status}</div>
              <div className="result-content">{int.title}</div>
              <span className="status-badge">{int.status}</span>
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}