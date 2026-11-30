import { useState, useEffect } from 'react';
import { useParams } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import api from '../../services/api';
import ProfileAvatar from '../../components/ProfileAvatar';
import { Link } from 'react-router-dom';

export default function PostDetailPage() {
  const { id } = useParams();
  const { user } = useAuth();
  const [post, setPost] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!user) {
      setLoading(false);
      return;
    }
    api.get(`/user/posts/${id}`)
      .then(response => setPost(response.data.data))
      .catch(() => setError('Post not found'))
      .finally(() => setLoading(false));
  }, [id, user]);

  const toggleLike = async () => {
    try {
      const response = post.liked
        ? await api.delete(`/user/posts/${id}/like`)
        : await api.post(`/user/posts/${id}/like`);
      setPost(previous => ({ ...previous, liked: response.data.data?.liked ?? !previous.liked,
        likeCount: response.data.data?.count ?? previous.likeCount }));
    } catch (requestError) {
      setError(requestError.response?.data?.message || 'Could not update the like.');
    }
  };

  if (loading) return <div className="loading-spinner"></div>;
  if (error || !post) return <div className="error-message">{error || 'Post not found'}</div>;

  return (
    <div className="feed-container">
      <div className="page-header">
        
        <h1 className="page-title">Post Details</h1>
      </div>
      <div className="feed-post">
        <div className="post-header">
          
          <ProfileAvatar imageId={post.authorProfilePictureId} name={post.authorName} size={44} />
          <span className="post-author">{post.authorProfileSlug ? <Link to={`/public/profile/${post.authorProfileSlug}`}>{post.authorName}</Link> : post.authorName}</span>
          <span className="post-time">{new Date(post.createdAt).toLocaleDateString()}</span>
        </div>
        <div className="post-content">{post.content}</div>
        {post.media?.map(media => (
          <div className="post-media" key={media.id}>
            {media.mimeType?.startsWith('video/') ? (
              <video controls preload="metadata" src={media.url} poster={media.thumbUrl || undefined} />
            ) : media.url ? (
              <img src={media.thumbUrl || media.url} alt="Post attachment" />
            ) : null}
          </div>
        ))}
        <div className="post-interactions">
          <button className="btn btn-sm" onClick={toggleLike}>{post.liked ? 'Unlike' : 'Like'} ({post.likeCount})</button>
          <span>{post.commentCount} comments</span>
        </div>
      </div>
    </div>
  );
}
