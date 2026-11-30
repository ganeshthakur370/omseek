import { useState, useEffect } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import api from '../../services/api';

export default function JobDetailPage() {
  const { id } = useParams();
  const { user } = useAuth();
  const [job, setJob] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [applying, setApplying] = useState(false);
  const [showApplicationForm, setShowApplicationForm] = useState(false);
  const [applicantName, setApplicantName] = useState(user?.fullName || '');
  const [linkedinUrl, setLinkedinUrl] = useState('');
  const [githubUrl, setGithubUrl] = useState('');
  const [resume, setResume] = useState(null);
  const navigate = useNavigate();

  useEffect(() => {
    api.get(`/public/jobs/${id}`)
      .then(res => setJob(res.data.data))
      .catch(() => setError('Failed to load job'))
      .finally(() => setLoading(false));
  }, [id]);

  const handleApply = async (event) => {
    event.preventDefault();
    setApplying(true);
    setError('');
    try {
      if (!applicantName.trim()) throw new Error('Enter your full name.');
      if (!/^https:\/\/(www\.)?linkedin\.com\//i.test(linkedinUrl.trim())) throw new Error('Enter a valid LinkedIn profile URL.');
      if (!resume || (resume.type !== 'application/pdf' && !resume.name.toLowerCase().endsWith('.pdf'))) throw new Error('Choose your CV as a PDF file.');
      const form = new FormData();
      form.append('file', resume);
      form.append('category', 'PRIVATE');
      form.append('relatedEntityType', 'RESUME');
      const uploaded = await api.post('/user/files', form, { headers: { 'Content-Type': 'multipart/form-data' } });
      await api.post(`/user/jobs/${id}/apply`, {
        applicantName: applicantName.trim(),
        linkedinUrl: linkedinUrl.trim() || null,
        githubUrl: githubUrl.trim() || null,
        resumeFileId: uploaded.data.data.id,
        coverLetter: null
      });
      navigate('/applications');
    } catch (err) {
      setError(err.response?.data?.message || err.message || 'Failed to submit your application.');
    } finally {
      setApplying(false);
    }
  };

  if (loading) return <div className="loading-spinner"></div>;
  if (error || !job) return <div className="error-message">{error || 'Job not found'}</div>;

  return (
    <div className="job-detail-container">
      <div className="job-header">
        
        <h1 className="job-title">{job.title}</h1>
        <p className="job-company">{job.companyName}</p>
      </div>

      <div className="job-content">
        <p><strong>Location:</strong> {job.location}</p>
        <p><strong>Employment Type:</strong> {job.employmentType}</p>
        <p><strong>Work Mode:</strong> {job.workMode}</p>
        <div className="job-description">
          <h3>Description</h3>
          <p>{job.description}</p>
        </div>

        {user && user.roles?.includes('CANDIDATE') && !showApplicationForm && (
          <button className="btn btn-primary btn-lg mt-4" onClick={() => setShowApplicationForm(true)}>
            <i className="fa fa-paper-plane me-2" />Apply Now
          </button>
        )}
        {showApplicationForm && <form className="om-panel mt-4" onSubmit={handleApply}>
          <h2 className="h5"><i className="fa fa-file-alt me-2" />Apply for this job</h2>
          <div className="mb-3"><label className="form-label" htmlFor="applicant-name">Full name</label><input id="applicant-name" className="form-control" value={applicantName} onChange={event => setApplicantName(event.target.value)} required maxLength={255} /></div>
          <div className="mb-3"><label className="form-label" htmlFor="applicant-linkedin">LinkedIn profile URL</label><input id="applicant-linkedin" type="url" className="form-control" value={linkedinUrl} onChange={event => setLinkedinUrl(event.target.value)} placeholder="https://www.linkedin.com/in/your-name" required /></div>
          <div className="mb-3"><label className="form-label" htmlFor="applicant-github">GitHub URL <span className="text-muted">(optional)</span></label><input id="applicant-github" type="url" className="form-control" value={githubUrl} onChange={event => setGithubUrl(event.target.value)} placeholder="https://github.com/your-name" /></div>
          <div className="mb-3"><label className="form-label" htmlFor="applicant-cv">CV (PDF only)</label><input id="applicant-cv" type="file" accept="application/pdf,.pdf" className="form-control" onChange={event => setResume(event.target.files?.[0] || null)} required /><div className="form-text">Your CV is private and visible to the hiring company for this application.</div></div>
          <button type="submit" className="btn btn-primary" disabled={applying || !applicantName.trim() || !linkedinUrl.trim() || !resume}>{applying ? 'Submitting…' : 'Submit application'}</button>
          <button type="button" className="btn btn-outline-secondary ms-2" onClick={() => setShowApplicationForm(false)} disabled={applying}>Cancel</button>
        </form>}
      </div>
    </div>
  );
}