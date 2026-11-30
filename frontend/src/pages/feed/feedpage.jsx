import { useCallback, useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import api from '../../services/api';
import ProfileAvatar from '../../components/ProfileAvatar';

function authorLabel(post) {
  return post.companyName || post.authorName || 'OMSeek member';
}

function PostCard({ post, onRefresh, currentUserId }) {
  const [comment, setComment] = useState('');
  const [comments, setComments] = useState([]);
  const [showComments, setShowComments] = useState(false);
  const [busy, setBusy] = useState(false);
  const [replyTo, setReplyTo] = useState(null);
  const [replyText, setReplyText] = useState('');
  const [actionError, setActionError] = useState('');
  const run = async (action) => {
    setBusy(true);
    setActionError('');
    try { await action(); await onRefresh(); } catch (error) { setActionError(error.response?.data?.message || 'This action could not be completed. Please try again.'); } finally { setBusy(false); }
  };
  const toggleComments = async () => {
    const next = !showComments;
    setShowComments(next);
    if (next) {
      const response = await api.get(`/user/posts/${post.id}/comments`);
      setComments(response.data.data?.comments || []);
    }
  };
  const addComment = async (event) => {
    event.preventDefault();
    if (!comment.trim()) return;
    await api.post(`/user/posts/${post.id}/comments`, { content: comment.trim(), parentCommentId: null });
    setComment('');
    const response = await api.get(`/user/posts/${post.id}/comments`);
    setComments(response.data.data?.comments || []);
  };
  const addReply = async (event, parentCommentId) => {
    event.preventDefault();
    if (!replyText.trim()) return;
    await api.post(`/user/posts/${post.id}/comments`, { content: replyText.trim(), parentCommentId });
    setReplyText(''); setReplyTo(null);
    const response = await api.get(`/user/posts/${post.id}/comments`);
    setComments(response.data.data?.comments || []);
  };
  const editPost = async () => {
    const next = window.prompt('Edit your post', post.content || '');
    if (next === null || !next.trim()) return;
    await run(() => api.patch(`/user/posts/${post.id}`, { content: next.trim() }));
  };
  const deletePost = async () => {
    if (!window.confirm('Delete this post? This cannot be undone.')) return;
    await run(() => api.delete(`/user/posts/${post.id}`));
  };
  const repost = async () => {
    const commentary = window.prompt('Add a thought to your repost (optional):', '');
    if (commentary === null) return;
    await run(() => api.post(`/user/posts/${post.id}/repost`, { commentary: commentary.trim() || null }));
  };
  const share = async () => {
    const url = `${window.location.origin}/posts/${post.id}`;
    if (navigator.share) await navigator.share({ title: 'OMSeek post', url });
    else { await navigator.clipboard.writeText(url); window.alert('Post link copied.'); }
  };
  return <article className="om-post-card">
    <div className="om-post-author">
      {post.companyId ? <div className="om-post-avatar">{authorLabel(post).slice(0, 1).toUpperCase()}</div> : <ProfileAvatar imageId={post.authorProfilePictureId} name={post.authorName} size={44} />}
      <div className="flex-grow-1"><strong>{post.companyId ? <Link to={`/company/${post.companyId}`}>{authorLabel(post)}</Link> : post.authorProfileSlug ? <Link to={`/public/profile/${post.authorProfileSlug}`}>{authorLabel(post)}</Link> : authorLabel(post)}</strong><div className="text-muted small">{post.postType || 'Post'} · {post.createdAt ? new Date(post.createdAt).toLocaleString() : ''}</div></div>
      <span className="badge text-bg-light">{post.visibility || 'PUBLIC'}</span>
      {post.authorId === currentUserId && <details className="om-post-menu"><summary className="btn btn-sm btn-light">More</summary><div className="om-post-menu-items"><button type="button" onClick={editPost}>Edit post</button><button type="button" className="text-danger" onClick={deletePost}>Delete post</button></div></details>}
    </div>
    {actionError && <div className="alert alert-danger py-2 mt-2" role="alert">{actionError}</div>}
    {post.latestReposterName && <div className="small text-muted mb-2"><i className="fa fa-retweet me-1" />{post.latestReposterName} reposted this{post.latestRepostCommentary ? ` · ${post.latestRepostCommentary}` : ''}</div>}
    {post.content && <p className="om-post-content">{post.content}</p>}
    {!!post.media?.length && <div className={`om-post-media count-${Math.min(post.media.length, 4)}`}>{post.media.map(file => file.mediaType === 'VIDEO' || file.mimeType?.startsWith('video/') ? <video key={file.id} src={file.url} controls preload="metadata" /> : file.mimeType?.startsWith('image/') ? <img key={file.id} src={file.url || file.thumbUrl} alt="Post attachment" /> : <a key={file.id} href={file.url} target="_blank" rel="noreferrer">View attachment</a>)}</div>}
    <div className="om-post-stats"><span>{post.likeCount || 0} reactions</span><span>{post.commentCount || 0} comments · {post.repostCount || 0} reposts</span></div>
    <div className="om-post-actions">
      <button disabled={busy} onClick={() => run(() => api({ method: post.liked ? 'delete' : 'post', url: `/user/posts/${post.id}/like` }))}><i className="fa fa-thumbs-up" /> {post.liked ? 'Liked' : 'Like'}</button>
      <button onClick={toggleComments}><i className="fa fa-comment" /> Comment</button>
      <button disabled={busy} onClick={repost}><i className="fa fa-retweet" /> {post.reposted ? 'Reposted' : 'Repost'}</button>
      <button disabled={busy} onClick={() => run(() => api({ method: post.saved ? 'delete' : 'post', url: `/user/posts/${post.id}/save` }))}><i className="fa fa-bookmark" /> {post.saved ? 'Saved' : 'Save'}</button>
      <button onClick={share}><i className="fa fa-share" /> Share</button>
    </div>
    {showComments && <div className="om-comments">{comments.map(item => <div className="om-comment" key={item.id}><ProfileAvatar imageId={item.authorProfilePictureId} name={item.authorName} size={30} /><strong>{item.authorName || 'Member'}</strong><span>{item.content}</span><button className="btn btn-link btn-sm p-0 ms-2" onClick={() => { setReplyTo(item.id); setReplyText(''); }}>Reply</button>{replyTo === item.id && <form className="d-flex gap-2 mt-2" onSubmit={event => addReply(event, item.id)}><input className="form-control form-control-sm" value={replyText} onChange={event => setReplyText(event.target.value)} placeholder={`Reply to ${item.authorName || 'member'}`} /><button className="btn btn-primary btn-sm">Reply</button></form>}</div>)}<form onSubmit={addComment}><input value={comment} onChange={e => setComment(e.target.value)} placeholder="Write a comment..." /><button className="btn btn-primary btn-sm">Send</button></form></div>}
  </article>;
}

export default function FeedPage() {
  const { user } = useAuth();
  const [posts, setPosts] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [loadingMore, setLoadingMore] = useState(false);
  const [content, setContent] = useState('');
  const [visibility, setVisibility] = useState('PUBLIC');
  const [mediaFiles, setMediaFiles] = useState([]);
  const [companyId, setCompanyId] = useState('');
  const [company, setCompany] = useState(null);
  const [connectionsCount, setConnectionsCount] = useState(0);
  const [loading, setLoading] = useState(true);
  const [posting, setPosting] = useState(false);
  const [error, setError] = useState('');
  const fileInput = useRef(null);
  const loadFeed = useCallback(async (nextPage = 0, append = false) => {
    try {
      const response = await api.get('/feed/public/feed', { params: { page: nextPage, size: 20 } });
      const data = response.data.data;
      setPosts(previous => append ? [...previous, ...(data?.posts || [])] : (data?.posts || []));
      setPage(data?.page || 0);
      setTotalPages(data?.totalPages || 1);
      setError('');
    } catch (requestError) {
      setError(requestError.response?.data?.message || 'The feed could not be loaded. Please try again.');
    } finally { setLoading(false); setLoadingMore(false); }
  }, []);
  const loadMore = () => { if (page + 1 < totalPages) { setLoadingMore(true); loadFeed(page + 1, true); } };
  useEffect(() => { loadFeed(); }, [loadFeed]);
  useEffect(() => {
    if (!user) return;
    api.get('/user/connections').then(response => setConnectionsCount(response.data.data?.totalElements || 0)).catch(() => setConnectionsCount(0));
    if (user.roles?.includes('COMPANY_ADMIN')) {
      api.get('/user/companies/me').then(response => setCompany(response.data.data)).catch(() => setCompany(null));
    }
  }, [user]);
  const submitPost = async event => {
    event.preventDefault();
    if (!content.trim() && mediaFiles.length === 0) return;
    setPosting(true); setError('');
    try {
      const mediaIds = [];
      for (const file of mediaFiles) {
        const body = new FormData(); body.append('file', file); body.append('category', 'PRIVATE'); body.append('relatedEntityType', 'POST');
        const uploaded = await api.post('/user/files', body, { headers: { 'Content-Type': 'multipart/form-data' } });
        mediaIds.push(uploaded.data.data.id);
      }
      await api.post('/user/posts', { content: content.trim(), postType: 'GENERAL', visibility, companyId: companyId || null, mediaIds });
      setContent(''); setMediaFiles([]); setCompanyId(''); if (fileInput.current) fileInput.current.value = '';
      await loadFeed();
    } catch (requestError) { setError(requestError.response?.data?.message || 'Your post could not be published.'); }
    finally { setPosting(false); }
  };
  return <div className="om-feed-layout">
    <aside className="om-feed-sidebar"><section className="om-sidebar-card"><div className="om-sidebar-cover" /><div className="om-sidebar-identity"><ProfileAvatar imageId={user?.profilePictureId} imageUrl={user?.profilePictureUrl} name={user?.fullName} size={66} className="om-sidebar-avatar" /><h3>{user?.fullName || 'Your profile'}</h3></div><p>{user?.headline || 'Build your professional presence on OMSeek'}</p><Link to="/profile">View profile</Link><p className="small text-muted mb-2"><i className="fa fa-user-friends me-1" />{connectionsCount} connections</p><hr /><Link to="/network">Grow your network</Link><Link to="/jobs">Explore jobs</Link></section></aside>
    <section className="om-feed-main"><h1 className="h4 mb-3">Your professional feed</h1>
      <form className="om-composer" onSubmit={submitPost}><div className="d-flex gap-2 align-items-start"><ProfileAvatar imageId={user?.profilePictureId} imageUrl={user?.profilePictureUrl} name={user?.fullName} size={44} /><textarea value={content} onChange={e => setContent(e.target.value)} placeholder="Share an update, achievement, project or idea..." rows="3" /></div>
        <div className="om-composer-footer"><div className="d-flex gap-2 flex-wrap align-items-center"><button type="button" className="btn btn-light btn-sm" onClick={() => fileInput.current?.click()}><i className="fa fa-image me-1" /> Photo / video</button><input ref={fileInput} hidden type="file" accept="image/*,video/mp4,video/webm,application/pdf" multiple onChange={e => setMediaFiles(Array.from(e.target.files || []))} /><select aria-label="Post visibility" value={visibility} onChange={e => setVisibility(e.target.value)} className="form-select form-select-sm"><option value="PUBLIC">Anyone</option><option value="CONNECTIONS">Connections</option><option value="FOLLOWERS">Followers</option><option value="PRIVATE">Only me</option></select>{company && <select aria-label="Post as" value={companyId} onChange={e => setCompanyId(e.target.value)} className="form-select form-select-sm"><option value="">Post as me</option><option value={company.id}>Post as {company.name}</option></select>}</div><button disabled={posting || (!content.trim() && mediaFiles.length === 0)} className="btn btn-primary btn-sm">{posting ? 'Publishing...' : 'Post'}</button></div>
        {mediaFiles.length > 0 && <div className="small text-muted mt-2">{mediaFiles.map(file => file.name).join(' · ')}</div>}
      </form>
      {error && <div className="alert alert-warning">{error} <button className="btn btn-link btn-sm" onClick={loadFeed}>Retry</button></div>}
      {loading ? <div className="loading-spinner">Loading feed...</div> : posts.length ? <>{posts.map(post => <PostCard key={post.id} post={post} currentUserId={user?.id} onRefresh={() => loadFeed(0, false)} />)}{page + 1 < totalPages && <div className="text-center my-3"><button className="btn btn-outline-primary" onClick={loadMore} disabled={loadingMore}>{loadingMore ? 'Loading...' : 'Load more posts'}</button></div>}</> : <div className="om-empty-feed">No public posts yet. Share the first update with the OMSeek community.</div>}
    </section>
    <aside className="om-feed-right"><section className="om-sidebar-card"><h3>Explore OMSeek</h3><Link to="/search">Find people and companies</Link><Link to="/network">Your network</Link><Link to="/jobs">Latest opportunities</Link><Link to="/profile">Complete your profile</Link></section></aside>
  </div>;
}
