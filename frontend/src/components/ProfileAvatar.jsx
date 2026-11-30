import { useEffect, useState } from 'react';
import api from '../services/api';

export default function ProfileAvatar({ userId, imageId, imageUrl, name, size = 44, className = '' }) {
  const [resolvedUrl, setResolvedUrl] = useState(imageUrl || '');

  useEffect(() => {
    let active = true;
    setResolvedUrl(imageUrl || '');
    if (!imageUrl && imageId) {
      api.get(`/user/files/${imageId}`)
        .then(response => { if (active) setResolvedUrl(response.data.data?.url || ''); })
        .catch(() => { if (active) setResolvedUrl(''); });
    }
    return () => { active = false; };
  }, [imageId, imageUrl]);

  const [imageFailed, setImageFailed] = useState(false);
  useEffect(() => setImageFailed(false), [resolvedUrl]);
  const initial = name?.trim()?.charAt(0)?.toUpperCase() || 'M';
  return resolvedUrl && !imageFailed
    ? <img src={resolvedUrl} alt={name ? `${name} profile` : 'Profile'} className={`om-avatar ${className}`} style={{ width: size, height: size }} onError={() => setImageFailed(true)} />
    : <div className={`om-avatar om-avatar-fallback ${className}`} style={{ width: size, height: size }} aria-label={name || 'Profile'}>{initial}</div>;
}
