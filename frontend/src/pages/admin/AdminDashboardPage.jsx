import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import api from '../../services/api';
import Logo from '../../components/Logo';

export default function AdminDashboardPage() {
  const [stats, setStats] = useState({});
  const [tab, setTab] = useState('users');
  const [users, setUsers] = useState([]);
  const [companies, setCompanies] = useState([]);
  const [reports, setReports] = useState([]);
  const [role, setRole] = useState('');
  const [status, setStatus] = useState('');
  const [reportStatus, setReportStatus] = useState('PENDING');
  const [companyStatus, setCompanyStatus] = useState('PENDING');
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState('');
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  const loadUsers = useCallback(async () => {
    const response = await api.get('/admin/users', { params: { page: 0, size: 50, role: role || undefined, status: status || undefined } });
    setUsers(response.data.data?.users || []);
  }, [role, status]);
  const loadCompanies = useCallback(async () => {
    const response = await api.get('/admin/companies', { params: { page: 0, size: 50, status: companyStatus || undefined } });
    setCompanies(response.data.data?.companies || []);
  }, [companyStatus]);
  const loadReports = useCallback(async () => {
    const response = await api.get('/admin/posts/reports', { params: { page: 0, size: 50, status: reportStatus || undefined } });
    setReports(response.data.data?.reports || []);
  }, [reportStatus]);
  const refresh = useCallback(async () => {
    setLoading(true); setError('');
    try {
      const results = await Promise.all([api.get('/admin/stats'), loadUsers(), loadCompanies(), loadReports()]);
      setStats(results[0].data.data || {});
    } catch (e) { setError(e.response?.data?.message || 'Administration data could not be loaded. Check that this account has the ADMIN role.'); }
    finally { setLoading(false); }
  }, [loadUsers, loadCompanies, loadReports]);
  useEffect(() => { refresh(); }, [refresh]);

  const runAction = async (id, action) => {
    setBusyId(id); setMessage(''); setError('');
    try { await action(); setMessage('Action completed successfully.'); await refresh(); }
    catch (e) { setError(e.response?.data?.message || 'The requested action failed.'); }
    finally { setBusyId(''); }
  };
  const reviewCompany = async (company, action) => {
    const reason = action === 'REJECT' ? (window.prompt('Reason for rejection:') || 'Does not meet verification requirements') : '';
    if (action === 'REJECT' && !reason.trim()) return;
    setBusyId(company.id); setMessage(''); setError('');
    try {
      const response = await api.post(`/admin/companies/${company.id}/review`, { action, reason });
      const updated = response.data.data;
      if (!response.data.success) throw new Error(response.data.message || 'Company review failed.');
      setCompanies(current => current.map(item => item.id === company.id ? { ...item, status: updated?.status || (action === 'APPROVE' ? 'VERIFIED' : action === 'REJECT' ? 'REJECTED' : 'INFO_REQUESTED'), rejectionReason: updated?.rejectionReason ?? item.rejectionReason } : item));
      setMessage(`${company.name} status updated to ${updated?.status || (action === 'APPROVE' ? 'VERIFIED' : action)}.`);
      if (action === 'APPROVE' && companyStatus === 'PENDING') setCompanyStatus('');
      await loadCompanies();
    } catch (e) { setError(e.response?.data?.message || e.message || 'The company status could not be updated.'); }
    finally { setBusyId(''); }
  };
  const reviewReport = (report, action) => runAction(report.id, () => api.post(`/admin/posts/reports/${report.id}/review`, null, { params: { action } }));
  const toggleUser = user => runAction(user.id, () => api.post(`/admin/users/${user.id}/${user.suspended || user.blocked ? 'unsuspend' : 'suspend'}`, null, { params: { reason: 'Administrative review' } }));

  return <div className="om-dashboard">
    <div className="om-dashboard-heading"><div className="d-flex align-items-center gap-3"><Logo variant="nav"/><div><span className="text-muted">Platform operations</span><h1 className="mb-0">Administration</h1><p className="mb-0">Manage members, company verification and community safety.</p></div></div></div>
    {error && <div className="alert alert-danger">{error}</div>}{message && <div className="alert alert-success">{message}</div>}
    <div className="om-metric-grid"><div className="om-metric"><span>Total members</span><strong>{stats.totalUsers ?? '—'}</strong></div><div className="om-metric"><span>Verified companies</span><strong>{stats.verifiedCompanies ?? '—'}</strong></div><div className="om-metric"><span>Active jobs</span><strong>{stats.activeJobs ?? '—'}</strong></div><div className="om-metric"><span>Applications</span><strong>{stats.totalApplications ?? '—'}</strong></div></div>
    <div className="om-panel mt-3">
      <div className="d-flex gap-2 flex-wrap mb-3" role="tablist"><button className={`btn ${tab === 'users' ? 'btn-primary' : 'btn-outline-primary'}`} onClick={() => setTab('users')}>Members</button><button className={`btn ${tab === 'companies' ? 'btn-primary' : 'btn-outline-primary'}`} onClick={() => setTab('companies')}>Company verification</button><button className={`btn ${tab === 'reports' ? 'btn-primary' : 'btn-outline-primary'}`} onClick={() => setTab('reports')}>Post reports</button></div>
      {loading ? <div className="loading-spinner">Loading administration data…</div> : <>
        {tab === 'users' && <><div className="d-flex gap-2 flex-wrap mb-3"><select className="form-select" style={{maxWidth:220}} value={role} onChange={e => setRole(e.target.value)}><option value="">All roles</option><option value="CANDIDATE">Candidate</option><option value="RECRUITER">Recruiter</option><option value="COMPANY_ADMIN">Company admin</option><option value="ADMIN">Admin</option></select><select className="form-select" style={{maxWidth:220}} value={status} onChange={e => setStatus(e.target.value)}><option value="">All statuses</option><option value="ACTIVE">Active</option><option value="SUSPENDED">Suspended</option></select><button className="btn btn-outline-secondary" onClick={loadUsers}>Apply filters</button></div>{users.map(user => <div className="om-list-row" key={user.id}><div className="flex-grow-1"><strong>{user.fullName}</strong><div className="small text-muted">{user.email} · {(user.roles || []).join(', ') || 'Member'}</div><div className="small">{user.headline || 'No headline'} · {user.location || 'Location not set'}</div></div><div className="d-flex align-items-center gap-2"><span className={`badge ${user.blocked || user.suspended ? 'text-bg-danger' : 'text-bg-success'}`}>{user.suspended ? 'Suspended' : user.blocked ? 'Blocked' : 'Active'}</span><button className="btn btn-sm btn-outline-secondary" disabled={busyId === user.id} onClick={() => toggleUser(user)}>{user.suspended || user.blocked ? 'Restore' : 'Suspend'}</button></div></div>)}{!users.length && <p className="text-muted">No members match these filters.</p>}</>}
        {tab === 'companies' && <><div className="d-flex gap-2 mb-3"><select className="form-select" style={{maxWidth:240}} value={companyStatus} onChange={e => setCompanyStatus(e.target.value)}><option value="">All companies</option><option value="PENDING">Pending</option><option value="VERIFIED">Verified</option><option value="REJECTED">Rejected</option><option value="INFO_REQUESTED">Information requested</option></select><button className="btn btn-outline-secondary" onClick={loadCompanies}>Apply</button></div>{companies.map(company => <div className="om-list-row" key={company.id}><div className="flex-grow-1"><strong>{company.name}</strong><div className="small text-muted">{company.officialEmail} · {company.status}</div>{company.rejectionReason && <div className="small text-danger">{company.rejectionReason}</div>}</div><div className="d-flex gap-1 flex-wrap"><Link to={`/company/${company.id}`} className="btn btn-sm btn-outline-secondary">View</Link><button className="btn btn-sm btn-success" disabled={busyId === company.id} onClick={() => reviewCompany(company, 'APPROVE')}>Approve</button><button className="btn btn-sm btn-outline-danger" disabled={busyId === company.id} onClick={() => reviewCompany(company, 'REJECT')}>Reject</button><button className="btn btn-sm btn-outline-primary" disabled={busyId === company.id} onClick={() => reviewCompany(company, 'REQUEST_INFO')}>Request info</button></div></div>)}{!companies.length && <p className="text-muted">No companies in this queue.</p>}</>}
        {tab === 'reports' && <><div className="d-flex gap-2 mb-3"><select className="form-select" style={{maxWidth:240}} value={reportStatus} onChange={e => setReportStatus(e.target.value)}><option value="PENDING">Pending</option><option value="">All reports</option><option value="DISMISSED">Dismissed</option><option value="ACTION_TAKEN">Action taken</option></select><button className="btn btn-outline-secondary" onClick={loadReports}>Apply</button></div>{reports.map(report => <div className="om-list-row align-items-start" key={report.id}><div className="flex-grow-1"><strong>Reported post</strong><p className="mb-1">{report.postContent || 'Post is no longer available'}</p><div className="small text-muted">Reason: {report.reason} · Reported by {report.reporterName || 'Member'} · {report.status}</div><Link to={`/posts/${report.postId}`} className="small">Open post</Link></div><div className="d-flex gap-1 flex-wrap"><button className="btn btn-sm btn-outline-secondary" disabled={busyId === report.id} onClick={() => reviewReport(report, 'DISMISS')}>Dismiss</button><button className="btn btn-sm btn-danger" disabled={busyId === report.id} onClick={() => reviewReport(report, 'ACTION_TAKEN')}>Remove post</button></div></div>)}{!reports.length && <p className="text-muted">No reports in this queue.</p>}</>}
      </>}
    </div>
  </div>;
}
