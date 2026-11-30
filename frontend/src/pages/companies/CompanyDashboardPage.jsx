import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import api from '../../services/api';
import ProfileAvatar from '../../components/ProfileAvatar';

export default function CompanyDashboardPage() {
  const { user } = useAuth();
  const [company, setCompany] = useState(null);
  const [jobs, setJobs] = useState([]);
  const [members, setMembers] = useState([]);
  const [applications, setApplications] = useState([]);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);
  const [postingJob, setPostingJob] = useState(false);
  const [jobMessage, setJobMessage] = useState('');
  const [jobForm, setJobForm] = useState({ title: '', description: '', location: '', employmentType: 'FULL_TIME', workMode: 'ONSITE' });
  useEffect(() => {
    let active = true;
    const load = async () => {
      try {
        const response = await api.get('/user/companies/me');
        const data = response.data.data;
        if (!active) return;
        setCompany(data);
        const [jobResult, memberResult] = await Promise.allSettled([
          api.get('/user/companies/' + data.id + '/jobs', { params: { page: 0, size: 20 } }),
          api.get('/user/companies/' + data.id + '/members')
        ]);
        if (!active) return;
        if (jobResult.status === 'fulfilled') {
          const companyJobs = jobResult.value.data.data?.jobs || [];
          setJobs(companyJobs);
          const applicationResults = await Promise.allSettled(companyJobs.map(job => api.get(`/user/jobs/${job.id}/applications`, { params: { page: 0, size: 50 } })));
          if (active) setApplications(applicationResults.flatMap(result => result.status === 'fulfilled' ? result.value.data.data?.applications || [] : []));
        }
        if (active && memberResult.status === 'fulfilled') setMembers(memberResult.value.data.data || []);
      } catch (requestError) {
        if (active) {
          setError(requestError.response?.status === 404
            ? 'This account is not linked to a company with an active administrator membership. Sign in with the company administrator account or ask a company admin to grant access.'
            : requestError.response?.data?.message || 'Company details could not be loaded. Please try again.');
        }
      } finally { if (active) setLoading(false); }
    };
    if (user) load(); else setLoading(false);
    return () => { active = false; };
  }, [user]);

  const approveRecruiter = async (member) => {
    try {
      await api.patch(`/user/companies/${company.id}/members/${member.id}/approve`);
      setMembers(current => current.map(item => item.id === member.id ? { ...item, status: 'ACTIVE', recruiterVerified: true } : item));
    } catch (requestError) {
      setError(requestError.response?.data?.message || 'Could not approve and verify this recruiter.');
    }
  };

  const handleJobSubmit = async (event) => {
    event.preventDefault();
    setPostingJob(true);
    setJobMessage('');
    try {
      const response = await api.post('/user/jobs', jobForm);
      const createdJob = response.data.data;
      setJobs((current) => [createdJob, ...current]);
      setJobForm({ title: '', description: '', location: '', employmentType: 'FULL_TIME', workMode: 'ONSITE' });
      setJobMessage('Job posted successfully.');
    } catch (requestError) {
      setJobMessage(requestError.response?.data?.message || 'Could not post the job. Check that the company is verified and your account is an active company admin.');
    } finally {
      setPostingJob(false);
    }
  };

  if (loading) return <div className="loading-spinner">Loading your company workspace...</div>;
  return <div className="om-dashboard">
    <div className="om-dashboard-heading"><div><span className="text-muted">Company workspace</span><h1>{company?.name || 'Company dashboard'}</h1><p>Manage your public presence, hiring activity and team.</p></div><Link className="btn btn-primary" to="/feed">Create a company post</Link></div>
    {error && <div className="alert alert-warning" role="alert">{error}</div>}
    {company && <>
      <section className="om-company-hero"><div className="om-company-mark">{company.name?.slice(0, 1)?.toUpperCase()}</div><div className="flex-grow-1"><h2>{company.name}</h2><p>{company.industry || 'Company'} · {company.headquarters || 'Location not set'}</p><span className={`badge ${company.status === 'VERIFIED' ? 'text-bg-success' : 'text-bg-warning'}`}>{company.status}</span></div><Link to={`/company/${company.id}`} className="btn btn-outline-primary">View public page</Link></section>
      <div className="om-metric-grid"><div className="om-metric"><span>Open jobs</span><strong>{jobs.length}</strong></div><div className="om-metric"><span>Applicants</span><strong>{applications.length}</strong></div><div className="om-metric"><span>Team members</span><strong>{members.length}</strong></div><div className="om-metric"><span>Verification</span><strong className="fs-5">{company.status}</strong></div><div className="om-metric"><span>Company posts</span><strong><Link to="/feed">View feed</Link></strong></div></div>
      {company.status === 'VERIFIED' && <section className="om-panel mt-3"><h2>Post a job</h2><p className="text-muted">Publish an opening for candidates to discover.</p>{jobMessage && <div className={`alert ${jobMessage === 'Job posted successfully.' ? 'alert-success' : 'alert-danger'}`} role="status">{jobMessage}</div>}<form onSubmit={handleJobSubmit}><div className="mb-3"><label className="form-label" htmlFor="job-title">Job title</label><input id="job-title" className="form-control" value={jobForm.title} onChange={event => setJobForm(current => ({ ...current, title: event.target.value }))} required maxLength={255} /></div><div className="mb-3"><label className="form-label" htmlFor="job-description">Description</label><textarea id="job-description" className="form-control" value={jobForm.description} onChange={event => setJobForm(current => ({ ...current, description: event.target.value }))} required rows={4} /></div><div className="row g-3"><div className="col-md-4"><label className="form-label" htmlFor="job-location">Location</label><input id="job-location" className="form-control" value={jobForm.location} onChange={event => setJobForm(current => ({ ...current, location: event.target.value }))} /></div><div className="col-md-4"><label className="form-label" htmlFor="job-employment">Employment type</label><select id="job-employment" className="form-select" value={jobForm.employmentType} onChange={event => setJobForm(current => ({ ...current, employmentType: event.target.value }))}><option value="FULL_TIME">Full time</option><option value="PART_TIME">Part time</option><option value="CONTRACT">Contract</option><option value="INTERNSHIP">Internship</option></select></div><div className="col-md-4"><label className="form-label" htmlFor="job-work-mode">Work mode</label><select id="job-work-mode" className="form-select" value={jobForm.workMode} onChange={event => setJobForm(current => ({ ...current, workMode: event.target.value }))}><option value="ONSITE">On-site</option><option value="REMOTE">Remote</option><option value="HYBRID">Hybrid</option></select></div></div><button className="btn btn-primary mt-3" type="submit" disabled={postingJob}>{postingJob ? 'Posting…' : 'Publish job'}</button></form></section>}
      <div className="row g-3 mt-1"><div className="col-lg-7"><section className="om-panel"><div className="d-flex justify-content-between align-items-center"><h2>Recent job openings</h2><Link to="/jobs">Browse jobs</Link></div>{jobs.length ? jobs.slice(0, 6).map(job => <div className="om-list-row" key={job.id}><div><strong>{job.title}</strong><div className="text-muted small">{job.location || 'Location flexible'}</div></div><span className="badge text-bg-light">{job.status || 'Published'}</span></div>) : <p className="text-muted mb-0">No job listings are available yet.</p>}</section></div><div className="col-lg-5"><section className="om-panel"><h2><i className="fa fa-users me-2" />Company team</h2>{members.length ? members.slice(0, 8).map(member => <div className="om-list-row" key={member.id}><div className="d-flex align-items-center gap-2"><ProfileAvatar imageId={member.userProfilePictureId} name={member.userName} size={40} /><div><strong>{member.userName || 'Team member'}</strong><div className="text-muted small">{member.memberRole} · {member.status}{member.recruiterVerified ? ' · Verified recruiter' : ''}</div></div>{member.memberRole === 'RECRUITER' && member.status === 'PENDING' && <button className="btn btn-sm btn-outline-primary" onClick={() => approveRecruiter(member)}><i className="fa fa-check me-1" />Approve & verify</button>}{member.memberRole === 'RECRUITER' && member.status === 'ACTIVE' && !member.recruiterVerified && <button className="btn btn-sm btn-outline-primary" onClick={async () => { try { await api.patch('/recruiter/profile/verification', null, { params: { recruiterUserId: member.userId, verified: true } }); setMembers(current => current.map(item => item.id === member.id ? { ...item, recruiterVerified: true } : item)); } catch (e) { setError(e.response?.data?.message || 'Could not verify recruiter.'); } }}><i className="fa fa-badge-check me-1" />Verify</button>}</div></div>) : <p className="text-muted mb-0">No team members to display.</p>}</section></div></div>
      <section className="om-panel mt-3"><h2><i className="fa fa-user-tie me-2" />Recent applicants</h2>{applications.length ? applications.slice(0, 10).map(application => <div className="om-list-row" key={application.id}><div><strong>{application.applicantName || application.candidateName}</strong><div className="small text-muted">{application.jobTitle} · {application.status}</div><div className="d-flex gap-3 small mt-1">{application.linkedinUrl && <a href={application.linkedinUrl} target="_blank" rel="noreferrer"><i className="fab fa-linkedin me-1" />LinkedIn</a>}{application.githubUrl && <a href={application.githubUrl} target="_blank" rel="noreferrer"><i className="fab fa-github me-1" />GitHub</a>}{application.resumeFileId && <button className="btn btn-link btn-sm p-0" onClick={async () => { try { const file = await api.get(`/user/files/${application.resumeFileId}`); window.open(file.data.data.url, '_blank', 'noopener,noreferrer'); } catch (e) { setError(e.response?.data?.message || 'Could not open the CV.'); } }}><i className="fa fa-file-pdf me-1" />View CV</button>}</div></div></div>) : <p className="text-muted mb-0">No applications yet.</p>}</section>
      <section className="om-panel mt-3"><h2>Company profile</h2><p>{company.description || 'Add a company description to help candidates understand your organisation.'}</p><div className="d-flex gap-2 flex-wrap"><Link to={`/company/${company.id}`} className="btn btn-outline-primary">Public company page</Link><Link to="/feed" className="btn btn-outline-secondary">Publish update</Link></div></section>
    </>}
  </div>;
}
