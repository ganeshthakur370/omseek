import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import api from '../../services/api';
import ProfileAvatar from '../../components/ProfileAvatar';

export default function RecruiterDashboardPage() {
  const { user } = useAuth();
  const [profile, setProfile] = useState(null);
  const [applications, setApplications] = useState([]);
  const [interviews, setInterviews] = useState([]);
  const [jobs, setJobs] = useState([]);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);
  const [candidateQuery, setCandidateQuery] = useState('');
  const [candidateResults, setCandidateResults] = useState([]);
  const [candidateLoading, setCandidateLoading] = useState(false);
  const [savedCandidates, setSavedCandidates] = useState(() => JSON.parse(localStorage.getItem('omseek_saved_candidates') || '[]'));
  useEffect(() => {
    let active = true;
    Promise.allSettled([
      api.get('/recruiter/profile').catch(() => ({ data: { data: null } })), api.get('/applications'), api.get('/interviews'), api.get('/user/jobs/me', { params: { page: 0, size: 20 } })
    ]).then(results => {
      if (!active) return;
      const [profileResult, applicationResult, interviewResult, jobResult] = results;
      if (profileResult.status === 'fulfilled') setProfile(profileResult.value.data.data);
      if (applicationResult.status === 'fulfilled') setApplications(applicationResult.value.data.data || []);
      if (interviewResult.status === 'fulfilled') setInterviews(interviewResult.value.data.data || []);
      if (jobResult.status === 'fulfilled') setJobs(jobResult.value.data.data?.jobs || []);
    }).finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [user]);
  const findCandidates = async event => { event.preventDefault(); if (candidateQuery.trim().length < 2) return; setCandidateLoading(true); try { const result = await api.get('/user/search', { params: { q: candidateQuery.trim(), type: 'PEOPLE', page: 0, size: 20 } }); setCandidateResults(result.data.data?.users || []); } catch (e) { setError(e.response?.data?.message || 'Candidate search is unavailable.'); } finally { setCandidateLoading(false); } };
  const toggleSavedCandidate = person => { const next = savedCandidates.some(item => item.id === person.id) ? savedCandidates.filter(item => item.id !== person.id) : [...savedCandidates, person]; setSavedCandidates(next); localStorage.setItem('omseek_saved_candidates', JSON.stringify(next)); };
  if (loading) return <div className="loading-spinner">Loading your recruiter workspace...</div>;
  return <div className="om-dashboard"><div className="om-dashboard-heading"><div><span className="text-muted">Recruiter workspace</span><h1>Welcome, {user?.fullName || 'Recruiter'}</h1><p>Manage hiring activity, candidates and your professional presence.</p></div><Link to="/feed" className="btn btn-primary">Share an update</Link></div>
    {error && <div className="alert alert-warning">{error}<div className="mt-2"><Link to="/profile">Set up your professional profile</Link></div></div>}
    <section className="om-profile-summary"><ProfileAvatar imageId={user?.profilePictureId} imageUrl={user?.profilePictureUrl} name={user?.fullName} size={64} className="om-large-avatar" /><div className="flex-grow-1"><h2>{user?.fullName}</h2><p>{profile?.designation || user?.headline || 'Recruiter'}{profile?.department ? ` · ${profile.department}` : ''}</p><span className={`badge ${profile?.verified ? 'text-bg-success' : 'text-bg-warning'}`}>{profile?.verified ? 'Verified recruiter' : 'Verification pending'}</span></div><Link to="/profile" className="btn btn-outline-primary">View profile</Link></section>
    <div className="om-metric-grid"><div className="om-metric"><span>Your job listings</span><strong>{jobs.length}</strong></div><div className="om-metric"><span>Applications</span><strong>{applications.length}</strong></div><div className="om-metric"><span>Interviews</span><strong>{interviews.length}</strong></div><div className="om-metric"><span>Shortlisted</span><strong>{applications.filter(item => item.status === 'SHORTLISTED').length}</strong></div></div>
    <div className="row g-3 mt-1"><div className="col-lg-7"><section className="om-panel"><div className="d-flex justify-content-between"><h2>Recent applications</h2><Link to="/applications">View all</Link></div>{applications.length ? applications.slice(0, 8).map(item => <div className="om-list-row" key={item.id}><div><strong>Application</strong><div className="text-muted small">Job ID: {item.jobId}</div></div><span className="badge text-bg-light">{item.status}</span></div>) : <p className="text-muted mb-0">No applications are available for your account yet.</p>}</section></div><div className="col-lg-5"><section className="om-panel"><h2>Upcoming interviews</h2>{interviews.length ? interviews.slice(0, 6).map(item => <div className="om-list-row" key={item.id}><div><strong>{item.title || 'Interview'}</strong><div className="text-muted small">{item.scheduledAt ? new Date(item.scheduledAt).toLocaleString() : 'Time not set'}</div></div><span className="badge text-bg-light">{item.status}</span></div>) : <p className="text-muted mb-0">No interviews scheduled yet.</p>}</section></div></div>
    <section className="om-panel mt-3"><div className="d-flex justify-content-between align-items-center flex-wrap gap-2"><div><h2>Candidate discovery</h2><p className="text-muted mb-0">Search public member profiles and save promising candidates to a local shortlist.</p></div><span className="badge text-bg-light">{savedCandidates.length} saved</span></div><form className="d-flex gap-2 mt-3" onSubmit={findCandidates}><input className="form-control" value={candidateQuery} onChange={e => setCandidateQuery(e.target.value)} placeholder="Search by name, skills or headline"/><button className="btn btn-primary" disabled={candidateLoading}>{candidateLoading ? 'Searching…' : 'Find candidates'}</button></form>{candidateResults.length > 0 && <div className="row g-2 mt-2">{candidateResults.map(person => <div className="col-md-6" key={person.id}><div className="border rounded-3 p-3 h-100"><strong>{person.fullName}</strong><div className="small text-muted mb-2">{person.headline || 'OMSeek member'} · {person.location || 'Location not specified'}</div><div className="d-flex gap-2">{person.profileSlug && <Link className="btn btn-sm btn-outline-primary" to={`/public/profile/${person.profileSlug}`}>View profile</Link>}<button className="btn btn-sm btn-outline-secondary" onClick={() => toggleSavedCandidate(person)}>{savedCandidates.some(item => item.id === person.id) ? 'Remove saved' : 'Save candidate'}</button></div></div></div>)}</div>}{candidateQuery.length >= 2 && !candidateLoading && candidateResults.length === 0 && <p className="small text-muted mt-2 mb-0">No candidates found for this search.</p>}{savedCandidates.length > 0 && <div className="mt-3"><h3 className="h6">Saved candidates</h3>{savedCandidates.map(person => <div className="om-list-row" key={person.id}><div><strong>{person.fullName}</strong><div className="small text-muted">{person.headline}</div></div>{person.profileSlug && <Link to={`/public/profile/${person.profileSlug}`}>Open profile</Link>}</div>)}</div>}</section>
    <section className="om-panel mt-3"><h2>Build your recruiter presence</h2><p>Share hiring updates, industry insights and company news. Your public posts appear in the OMSeek community feed.</p><div className="d-flex gap-2 flex-wrap"><Link to="/feed" className="btn btn-outline-primary">Open community feed</Link><Link to="/profile" className="btn btn-outline-secondary">Edit professional profile</Link><Link to="/jobs" className="btn btn-outline-secondary">Explore jobs</Link></div></section>
  </div>;
}
