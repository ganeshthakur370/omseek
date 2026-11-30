import { useState, useEffect } from 'react';
import api from '../../services/api';
import { Link } from 'react-router-dom';
import ProfileAvatar from '../../components/ProfileAvatar';

export default function SearchPage() {
  const [query, setQuery] = useState('');
  const [results, setResults] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    if (query.length >= 2) {
      const timer = window.setTimeout(() => {
      setLoading(true);
      api.get('/user/search', { params: { q: query } })
        .then(res => {
          const data = res.data.data || {};
          const combined = [
            ...(data.users || []).map(item => ({ id: item.id, type: 'Person', displayName: item.fullName, profilePictureId: item.profilePictureId, url: item.profileSlug ? `/public/profile/${item.profileSlug}` : null })),
            ...(data.companies || []).map(item => ({ id: item.id, type: 'Company', displayName: item.name, url: `/company/${item.id}` })),
            ...(data.jobs || []).map(item => ({ id: item.id, type: 'Job', displayName: item.title, url: `/jobs/${item.id}` })),
            ...(data.posts || []).map(item => ({ id: item.id, type: 'Post', displayName: item.content, url: `/posts/${item.id}` })),
            ...(data.hashtags || []).map(item => ({ id: item.id, type: 'Hashtag', displayName: `#${item.tag}`, url: null }))
          ];
          setResults(combined);
        })
        .catch(() => setError('Search failed'))
        .finally(() => setLoading(false));
      }, 300);
      return () => window.clearTimeout(timer);
    }
    setResults([]);
    setLoading(false);
  }, [query]);

  return (
    <div className="search-container">
      <div className="page-header">
        <h1 className="page-title">Search</h1>
      </div>

      <div className="search-form">
        <input
          type="search"
          value={query}
          onChange={(e) => { setQuery(e.target.value); setError(''); }}
          placeholder="Search for people, jobs, companies..."
          className="form-control form-control-lg flex-grow-1"
          style={{ minHeight: 56, fontSize: '1.1rem' }}
          aria-label="Search people, jobs, companies and posts"
        />
        <button className="btn btn-primary" onClick={() => setQuery(query)}>Search</button>
      </div>

      {loading && <div className="loading-spinner">Searching...</div>}

      {error && <div className="error-message">{error}</div>}

      {results.length > 0 && (
        <div className="results-section">
          <h2>Results for "{query}"</h2>
          {results.map(result => (
            <div key={result.id} className="result-item">
              <div className="d-flex align-items-center gap-2">{result.type === 'Person' && <ProfileAvatar imageId={result.profilePictureId} name={result.displayName} size={42} />}<div><div className="result-type">{result.type}</div><div className="result-content">{result.displayName}</div></div></div>
              {result.url && <Link to={result.url} className="result-link">View Details</Link>}
            </div>
          ))}
        </div>
      )}

      {error && <div className="error-message">{error}</div>}
    </div>
  );
}