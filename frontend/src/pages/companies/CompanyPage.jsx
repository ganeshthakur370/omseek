import { useState, useEffect } from 'react';
import { Link, useParams } from 'react-router-dom';
import api from '../../services/api';

export default function CompanyPage() {
  const { id } = useParams();
  const [company, setCompany] = useState(null);
  const [loading, setLoading] = useState(true);
  const [following, setFollowing] = useState(false);
  const [posts, setPosts] = useState([]);
  const [busy, setBusy] = useState(false);

  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  useEffect(() => {
    Promise.all([api.get(`/public/companies/${id}`), api.get(`/public/companies/${id}/posts`, { params: { page: 0, size: 20 } }).catch(() => null)])
      .then(([res, feed]) => { setCompany(res.data.data); setPosts(feed?.data?.data?.posts || []); })
      .catch(() => setError('Failed to load company'))
      .finally(() => setLoading(false));
  }, [id]);

  const toggleFollow = async () => {
    setBusy(true); setNotice('');
    try {
      if (following) { await api.delete(`/user/follow/companies/${id}`); setFollowing(false); setNotice('You unfollowed this company.'); }
      else { await api.post(`/user/follow/companies/${id}`); setFollowing(true); setNotice('You are now following this company.'); }
    } catch (requestError) { setNotice(requestError.response?.data?.message || 'Could not update your follow status.'); }
    finally { setBusy(false); }
  };

  if (loading) return <div className="loading-spinner">Loading company…</div>;
  if (error || !company) return <div className="error-message">{error || 'Company not found'}</div>;

  return (
    <div className="company-container">
      <div className="page-header">
        <h1 className="page-title">{company.name}</h1>
      </div>

      <div className="profile-content">
        {company.logoUrl && <img src={company.logoUrl} alt={`${company.name} logo`} className="company-logo" />}
        <div className="profile-info">
          <p><strong>Industry:</strong> {company.industry}</p>
          <p><strong>Headquarters:</strong> {company.headquarters}</p>
          <p><strong>Size:</strong> {company.size}</p>
          <p><strong>Description:</strong> {company.description}</p>
        </div>

        <div className="profile-actions d-flex gap-2 flex-wrap">
          <button className="btn btn-primary" onClick={() => window.location.href = `/jobs?company=${encodeURIComponent(company.name)}`}>View Open Jobs</button>
          <button className="btn btn-outline-primary" onClick={toggleFollow} disabled={busy}>{busy ? 'Please wait...' : following ? 'Following' : 'Follow company'}</button>
        </div>
        {notice && <div className="alert alert-info mt-3">{notice}</div>}
      </div>
      <section className="mt-4"><div className="d-flex justify-content-between align-items-center mb-3"><h2 className="h4 mb-0">Company updates</h2><span className="text-muted small">Public posts</span></div>{posts.length ? posts.map(post => <article className="om-post-card mb-3" key={post.id}><div className="om-post-author"><div className="om-post-avatar" aria-label={`${company.name} company`}>{company.name?.slice(0,1)}</div><div><strong>{company.name}</strong><div className="small text-muted">{post.createdAt ? new Date(post.createdAt).toLocaleString() : 'Recent update'}</div></div></div>{post.latestReposterName && <div className="small text-muted mb-2">{post.latestReposterName} reposted this{post.latestRepostCommentary ? ` · ${post.latestRepostCommentary}` : ''}</div>}{post.content && <p className="om-post-content">{post.content}</p>}{post.media?.map(media => media.mediaType === 'VIDEO' ? <video key={media.id} src={media.url} controls className="w-100" /> : media.mimeType?.startsWith('image/') ? <img key={media.id} src={media.url} alt="Company update" className="img-fluid rounded" /> : <a key={media.id} href={media.url}>View attachment</a>)}<div className="small text-muted mt-2">{post.likeCount || 0} reactions · {post.commentCount || 0} comments · {post.repostCount || 0} reposts</div><Link to={`/posts/${post.id}`} className="btn btn-sm btn-outline-primary mt-2">Open post</Link></article>) : <div className="alert alert-light">No public company updates yet.</div>}</section>
    </div>
  );
}