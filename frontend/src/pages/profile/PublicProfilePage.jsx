import { useState, useEffect } from 'react';
import { Link, useParams } from 'react-router-dom';
import api from '../../services/api';
import { useAuth } from '../../context/AuthContext';
import ProfileAvatar from '../../components/ProfileAvatar';

export default function PublicProfilePage() {
  const { slug } = useParams();
  const { user } = useAuth();
  const [profile, setProfile] = useState(null);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState('');
  const [connectionsCount, setConnectionsCount] = useState(0);

  useEffect(() => {
    setLoading(true);
    api.get(`/public/profile/${slug}`)
      .then(response => {
        setProfile(response.data.data);
        setConnectionsCount(response.data.data?.connectionsCount || 0);
      })
      .catch(() => setProfile(null))
      .finally(() => setLoading(false));
  }, [slug]);

  const connect = async () => {
    if (!profile?.id) return;
    setBusy(true); setNotice('');
    try {
      await api.post('/user/connections', null, { params: { addresseeId: profile.id } });
      setNotice('Connection request sent.');
    } catch (error) { setNotice(error.response?.data?.message || 'Could not send the connection request.'); }
    finally { setBusy(false); }
  };

  const follow = async () => {
    if (!profile?.id) return;
    setBusy(true); setNotice('');
    try {
      await api.post(`/user/follow/users/${profile.id}`);
      setNotice('You are now following this member.');
    } catch (error) { setNotice(error.response?.data?.message || 'Could not follow this member.'); }
    finally { setBusy(false); }
  };

  if (loading) return <div className="loading-spinner">Loading profile...</div>;
  if (!profile) return <div className="empty-state">Profile not found</div>;
  const isOwnProfile = user?.id === profile.id;

  return <div className="public-profile om-public-profile">
    <section className="om-panel p-0 overflow-hidden">
      <div className="om-public-cover">{profile.coverImageUrl && <img src={profile.coverImageUrl} alt="Profile cover" onError={event => { event.currentTarget.style.display = 'none'; }} />}</div>
      <div className="p-4">
        <div className="d-flex flex-wrap align-items-end gap-3">
          <ProfileAvatar imageId={profile.profilePictureId} imageUrl={profile.profilePictureUrl} name={profile.fullName} size={112} />
          <div className="flex-grow-1"><h1 className="h3 mb-1">{profile.fullName}</h1><p className="mb-1">{profile.headline || 'OMSeek member'}</p><div className="text-muted small">{profile.location || 'Location not added'} · <i className="fa fa-user-friends" /> {connectionsCount} connections</div></div>
          {!isOwnProfile && user?.id && <div className="d-flex gap-2"><button className="btn btn-primary" onClick={connect} disabled={busy}><i className="fa fa-user-plus me-1" />Connect</button><button className="btn btn-outline-primary" onClick={follow} disabled={busy}><i className="fa fa-user-check me-1" />Follow</button><Link className="btn btn-outline-secondary" to="/messages"><i className="fa fa-comment me-1" />Message</Link></div>}
          {isOwnProfile && <Link className="btn btn-outline-primary" to="/profile">Edit profile</Link>}
        </div>
        {notice && <div className="alert alert-info mt-3 mb-0">{notice}</div>}
      </div>
    </section>
    <section className="om-panel mt-3"><h2 className="h5">About</h2><p className="mb-0" style={{ whiteSpace: 'pre-wrap' }}>{profile.about || 'No about information has been added.'}</p></section>
    <section className="om-panel mt-3"><h2 className="h5">Experience, education and achievements</h2>
      {(profile.sections || []).filter(section => section.visibility !== 'PRIVATE').map(section => <div className="om-list-row align-items-start" key={section.id}><div className="flex-grow-1"><strong>{section.title}</strong><div className="text-muted small">{section.institution || section.issuingAuthority || section.sectionType}{section.startDate ? ` · ${section.startDate}` : ''}{section.endDate ? ` – ${section.endDate}` : section.isCurrent ? ' – Present' : ''}</div>{section.description && <p className="mb-1 mt-2">{section.description}</p>}{section.skills && <div className="small text-muted">{section.skills}</div>}{section.credentialUrl && <a href={section.credentialUrl} target="_blank" rel="noreferrer">View credential</a>}{section.githubUrl && <a className="ms-2" href={section.githubUrl} target="_blank" rel="noreferrer">GitHub</a>}{section.liveUrl && <a className="ms-2" href={section.liveUrl} target="_blank" rel="noreferrer">Project</a>}</div><span className="badge text-bg-light">{section.sectionType}</span></div>)}
      {!profile.sections?.length && <p className="text-muted mb-0">No profile sections are public yet.</p>}
    </section>
    <section className="om-panel mt-3"><h2 className="h5">Contact and links</h2><div className="d-flex flex-wrap gap-3">{profile.website && <a href={profile.website} target="_blank" rel="noreferrer">Website</a>}{profile.githubUrl && <a href={profile.githubUrl} target="_blank" rel="noreferrer">GitHub</a>}{profile.portfolioUrl && <a href={profile.portfolioUrl} target="_blank" rel="noreferrer">Portfolio</a>}{!profile.website && !profile.githubUrl && !profile.portfolioUrl && <span className="text-muted">No public links added.</span>}</div></section>
  </div>;
}
