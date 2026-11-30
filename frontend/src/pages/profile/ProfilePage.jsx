import { useState, useEffect } from 'react';
import { useAuth } from '../../context/AuthContext';
import api from '../../services/api';
import { useNavigate } from 'react-router-dom';
import ProfileAvatar from '../../components/ProfileAvatar';

export default function ProfilePage() {
  const { user, updateUser } = useAuth();
  const [profile, setProfile] = useState(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [editMode, setEditMode] = useState(false);
  const [profilePicture, setProfilePicture] = useState(null);
  const [coverImage, setCoverImage] = useState(null);
  const [error, setError] = useState('');
  const [sectionForm, setSectionForm] = useState({ sectionType: 'EDUCATION', title: '', institution: '', description: '', visibility: 'PUBLIC' });
  const [addingSection, setAddingSection] = useState(false);
  const [connectionsCount, setConnectionsCount] = useState(0);
  const navigate = useNavigate();

  useEffect(() => {
    if (!user) return;
    Promise.all([api.get('/user/profile'), api.get('/user/connections')])
      .then(([response, connections]) => {
        setProfile(response.data.data);
        setConnectionsCount(response.data.data?.connectionsCount ?? connections.data.data?.totalElements ?? 0);
      })
      .catch(() => navigate('/dashboard'))
      .finally(() => setLoading(false));
  }, [user, navigate]);

  const uploadPublicImage = async (file, relatedEntityType) => {
    if (!file) return null;
    const body = new FormData();
    body.append('file', file);
    body.append('category', 'PUBLIC');
    body.append('relatedEntityType', relatedEntityType);
    body.append('relatedEntityId', user.id);
    const response = await api.post('/user/files', body, {
      headers: { 'Content-Type': 'multipart/form-data' }
    });
    return response.data.data;
  };

  const handleUpdate = async (event) => {
    event.preventDefault();
    if (!profile || !user) return;
    setSaving(true);
    setError('');
    try {
      const changes = {
        fullName: profile.fullName,
        headline: profile.headline,
        about: profile.about,
        location: profile.location,
        phone: profile.phone,
        website: profile.website,
        githubUrl: profile.githubUrl,
        portfolioUrl: profile.portfolioUrl,
        profilePictureId: profile.profilePictureId || null,
        coverImageId: profile.coverImageId || null
      };
      let profilePictureUrl = profile.profilePictureUrl;
      let coverImageUrl = profile.coverImageUrl;

      if (profilePicture) {
        const uploaded = await uploadPublicImage(profilePicture, 'PROFILE_PICTURE');
        changes.profilePictureId = uploaded.id;
        profilePictureUrl = uploaded.url;
      }
      if (coverImage) {
        const uploaded = await uploadPublicImage(coverImage, 'COVER_IMAGE');
        changes.coverImageId = uploaded.id;
        coverImageUrl = uploaded.url;
      }

      const response = await api.patch('/user/profile', changes);
      const updatedProfile = {
        ...response.data.data,
        profilePictureUrl,
        coverImageUrl
      };
      setProfile(updatedProfile);
      updateUser({
        fullName: updatedProfile.fullName,
        headline: updatedProfile.headline,
        profilePictureId: updatedProfile.profilePictureId,
        profilePictureUrl
      });
      setProfilePicture(null);
      setCoverImage(null);
      setEditMode(false);
    } catch (uploadError) {
      setError(uploadError.response?.data?.message || 'Could not save your profile. Please try again.');
    } finally {
      setSaving(false);
    }
  };

  const addSection = async (event) => {
    event.preventDefault();
    setAddingSection(true); setError('');
    try {
      const response = await api.post('/user/profile/sections', sectionForm);
      setProfile(previous => ({ ...previous, sections: [...(previous.sections || []), response.data.data] }));
      setSectionForm({ sectionType: 'EDUCATION', title: '', institution: '', description: '', visibility: 'PUBLIC' });
    } catch (requestError) { setError(requestError.response?.data?.message || 'Could not add this profile section.'); }
    finally { setAddingSection(false); }
  };

  const deleteSection = async (sectionId) => {
    if (!window.confirm('Delete this profile section?')) return;
    try {
      await api.delete(`/user/profile/sections/${sectionId}`);
      setProfile(current => ({ ...current, sections: current.sections.filter(section => section.id !== sectionId) }));
    } catch (requestError) {
      setError(requestError.response?.data?.message || 'Could not delete this profile section.');
    }
  };

  const handleChange = (event) => {
    const { name, value } = event.target;
    setProfile(previous => ({ ...previous, [name]: value }));
  };

  if (loading) return <div className="loading-spinner"></div>;
  if (!profile) return <div className="empty-state">Profile not found</div>;

  return (
    <div className="profile-container">
      <section className="om-own-profile-hero">
        <div className="om-own-profile-cover">
          {profile.coverImageUrl ? <img src={profile.coverImageUrl} alt="Profile cover" onError={event => { event.currentTarget.style.display = 'none'; }} /> : <div className="om-cover-placeholder" />}
        </div>
        <div className="om-own-profile-identity">
          <ProfileAvatar imageId={profile.profilePictureId} imageUrl={profile.profilePictureUrl} name={profile.fullName} size={112} />
          <div className="om-own-profile-name"><h1>{profile.fullName}</h1><p>{profile.headline || 'Add a professional headline'}</p><span>{connectionsCount} connections</span></div>
          <button className="btn btn-outline-primary ms-auto" onClick={() => setEditMode(true)}><i className="fa fa-pen me-1" />Edit profile</button>
        </div>
      </section>
      {error && <div className="error-message">{error}</div>}

      {editMode ? (
        <form onSubmit={handleUpdate}>
          <div className="form-group">
            <label htmlFor="fullName">Full Name</label>
            <input id="fullName" name="fullName" value={profile.fullName || ''} onChange={handleChange} required className="profile-input" />
          </div>
          <div className="form-group">
            <label htmlFor="headline">Headline</label>
            <input id="headline" name="headline" value={profile.headline || ''} onChange={handleChange} className="profile-input" />
          </div>
          <div className="form-group">
            <label htmlFor="about">About</label>
            <textarea id="about" name="about" value={profile.about || ''} onChange={handleChange} className="profile-input" />
          </div>
          <div className="form-group"><label htmlFor="location">Location</label><input id="location" name="location" value={profile.location || ''} onChange={handleChange} className="profile-input" /></div>
          <div className="form-group"><label htmlFor="website">Website</label><input id="website" name="website" type="url" value={profile.website || ''} onChange={handleChange} className="profile-input" /></div>
          <div className="form-group"><label htmlFor="githubUrl">GitHub URL</label><input id="githubUrl" name="githubUrl" type="url" value={profile.githubUrl || ''} onChange={handleChange} className="profile-input" /></div>
          <div className="form-group"><label htmlFor="portfolioUrl">Portfolio URL</label><input id="portfolioUrl" name="portfolioUrl" type="url" value={profile.portfolioUrl || ''} onChange={handleChange} className="profile-input" /></div>
          <div className="form-group">
            <label htmlFor="profilePicture">Profile picture</label>
            <input id="profilePicture" type="file" accept="image/jpeg,image/png,image/gif" onChange={event => setProfilePicture(event.target.files?.[0] || null)} />
          </div>
          <div className="form-group">
            <label htmlFor="coverImage">Cover image</label>
            <input id="coverImage" type="file" accept="image/jpeg,image/png,image/gif" onChange={event => setCoverImage(event.target.files?.[0] || null)} />
          </div>
          {(profilePicture || coverImage) && <div className="form-text mb-3">Selected files: {[profilePicture?.name, coverImage?.name].filter(Boolean).join(', ')}</div>}
          <button type="submit" className="btn btn-primary" disabled={saving}>{saving ? 'Saving...' : 'Save Changes'}</button>
          <button type="button" className="btn btn-secondary" onClick={() => setEditMode(false)} disabled={saving}>Cancel</button>
        </form>
      ) : (
        <div className="profile-content">
          <div className="om-profile-completion d-flex justify-content-between align-items-center"><div><strong>Your profile</strong><div className="small text-muted"><i className="fa fa-user-friends me-1" />{connectionsCount} connections</div></div><div className="text-end"><strong>Profile completion</strong><div>{profile.completionPercentage || 0}%</div></div></div>
          <div className="profile-info">
            <p><strong>Name:</strong> {profile.fullName}</p>
            <p><strong>Headline:</strong> {profile.headline || 'None'}</p>
            <p><strong>About:</strong> {profile.about || 'None'}</p>
            <p><strong>Location:</strong> {profile.location || 'Not added'}</p>
            {profile.website && <p><strong>Website:</strong> <a href={profile.website} target="_blank" rel="noreferrer">{profile.website}</a></p>}
            {profile.githubUrl && <p><strong>GitHub:</strong> <a href={profile.githubUrl} target="_blank" rel="noreferrer">{profile.githubUrl}</a></p>}
          </div>
          <div className="om-panel mt-3"><h2>Education, experience and achievements</h2>{(profile.sections || []).map(section => <div className="om-list-row align-items-start" key={section.id}><div><strong>{section.title}</strong><div className="text-muted small">{section.institution || section.issuingAuthority || section.sectionType} {section.startDate ? ` · ${section.startDate}` : ''} {section.endDate ? ` – ${section.endDate}` : section.isCurrent ? ' – Present' : ''}</div>{section.description && <p className="mb-1 mt-2">{section.description}</p>}{section.skills && <div className="small text-muted">{section.skills}</div>}{section.credentialUrl && <a href={section.credentialUrl} target="_blank" rel="noreferrer">View credential</a>}{section.githubUrl && <a className="ms-2" href={section.githubUrl} target="_blank" rel="noreferrer">GitHub</a>}{section.liveUrl && <a className="ms-2" href={section.liveUrl} target="_blank" rel="noreferrer">Live project</a>}</div><div className="d-flex align-items-start gap-2"><span className="badge text-bg-light">{section.sectionType}</span><button type="button" className="btn btn-sm btn-outline-danger" onClick={() => deleteSection(section.id)} aria-label={`Delete ${section.title || section.sectionType} section`}><i className="fa fa-trash" /></button></div></div>)}{!profile.sections?.length && <p className="text-muted">Add education, work experience, certifications, projects and achievements to build your profile.</p>}
            <form className="row g-2 mt-3" onSubmit={addSection}><div className="col-md-4"><label className="form-label">Section type</label><select className="form-select" value={sectionForm.sectionType} onChange={e => setSectionForm(v => ({ ...v, sectionType: e.target.value }))}><option value="EDUCATION">Education</option><option value="WORK_EXPERIENCE">Work experience</option><option value="SKILLS">Skills</option><option value="CERTIFICATIONS">Certifications</option><option value="PROJECTS">Projects</option><option value="ACHIEVEMENTS">Achievements</option><option value="PUBLICATIONS">Publications</option><option value="LICENSES">Licenses</option><option value="LANGUAGES">Languages</option></select></div><div className="col-md-4"><label className="form-label">Title</label><input className="form-control" required value={sectionForm.title} onChange={e => setSectionForm(v => ({ ...v, title: e.target.value }))} /></div><div className="col-md-4"><label className="form-label">Institution / organisation</label><input className="form-control" value={sectionForm.institution} onChange={e => setSectionForm(v => ({ ...v, institution: e.target.value }))} /></div><div className="col-12"><label className="form-label">Description</label><textarea className="form-control" rows="2" value={sectionForm.description} onChange={e => setSectionForm(v => ({ ...v, description: e.target.value }))} /></div><div className="col-auto"><button className="btn btn-outline-primary" disabled={addingSection}>{addingSection ? 'Adding...' : 'Add section'}</button></div></form></div>
        </div>
      )}
    </div>
  );
}
