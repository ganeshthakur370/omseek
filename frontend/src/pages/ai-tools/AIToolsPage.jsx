import { useState } from 'react';
import { useAuth } from '../../context/AuthContext';
import api from '../../services/api';

export default function AIToolsPage() {
  const { user } = useAuth();
  const [result, setResult] = useState('');
  const [input, setInput] = useState('');
  const [loading, setLoading] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!input.trim()) return;
    setLoading(true);
    try {
      const res = await api.post('/user/ai/improve-about', { currentAbout: input, targetRole: user?.headline || 'Professional', industry: 'General', keyAchievements: '' });
      setResult(res.data.data?.result || 'No response was returned.');
    } catch (err) {
      setResult('Error generating response');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="application-container">
      <div className="page-header">
        
        <h1 className="page-title">AI Tools</h1>
      </div>

      <div className="profile-content">
        <form onSubmit={handleSubmit} className="form-group">
          <label style={{ display: 'block', marginBottom: '0.5rem', fontWeight: '600' }}>Ask AI</label>
          <textarea
            value={input}
            onChange={(e) => setInput(e.target.value)}
            placeholder="Type your question..."
            className="profile-input"
            rows="4"
          />
          <button type="submit" className="btn btn-primary btn-lg mt-2" disabled={loading}>
            {loading ? 'Processing...' : 'Submit'}
          </button>
        </form>

        {result && (
          <div className="network-card" style={{ marginTop: '1rem' }}>
            <h3>AI Response</h3>
            <p>{result}</p>
          </div>
        )}
      </div>
    </div>
  );
}