import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import api from '../../services/api';
import ProfileAvatar from '../../components/ProfileAvatar';

export default function NetworkPage() {
  const { user } = useAuth();
  const [connections, setConnections] = useState([]);
  const [suggestions, setSuggestions] = useState([]);
  const [pending, setPending] = useState([]);
  const [sent, setSent] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const load = useCallback(async () => {
    try {
      const [network, people, requests] = await Promise.all([
        api.get('/user/connections'), api.get('/user/connections/suggestions'), api.get('/user/connections/pending')
      ]);
      setConnections(network.data.data?.connections || []);
      setSuggestions(people.data.data || []);
      const invitations = requests.data.data?.connections || [];
      setPending(invitations.filter(item => item.direction === 'RECEIVED'));
      setSent(invitations.filter(item => item.direction === 'SENT'));
      setError('');
    } catch (requestError) { setError(requestError.response?.data?.message || 'Your network could not be loaded.'); }
    finally { setLoading(false); }
  }, []);
  useEffect(() => { if (user) load(); else setLoading(false); }, [user, load]);
  const sendRequest = async id => { try { await api.post('/user/connections', null, { params: { addresseeId: id } }); await load(); } catch (requestError) { setError(requestError.response?.data?.message || 'Connection request could not be sent.'); } };
  const respond = async (id, accept) => { await api.patch(`/user/connections/${id}/${accept ? 'accept' : 'reject'}`); await load(); };
  const cancel = async id => { await api.patch(`/user/connections/${id}/cancel`); await load(); };
  return <div className="om-dashboard"><div className="om-dashboard-heading"><div><span className="text-muted">Professional network</span><h1>My Network</h1><p>Connect with people and grow your professional community.</p></div><Link to="/search" className="btn btn-outline-primary">Find people</Link></div>
    {error && <div className="alert alert-warning">{error}</div>}{loading ? <div className="loading-spinner">Loading your network...</div> : <>
      {!!pending.length && <section className="om-panel mb-3"><h2>Connection requests</h2>{pending.map(item => <div className="om-list-row" key={item.id}><div className="d-flex align-items-center gap-2"><ProfileAvatar imageId={item.userProfilePictureId} name={item.userName} size={40} /><div><strong>{item.userName}</strong><div className="text-muted small">{item.userHeadline || 'OMSeek member'}</div></div></div><div className="d-flex gap-2"><button className="btn btn-primary btn-sm" onClick={() => respond(item.id, true)}>Accept</button><button className="btn btn-outline-secondary btn-sm" onClick={() => respond(item.id, false)}>Ignore</button></div></div>)}</section>}
      {!!sent.length && <section className="om-panel mb-3"><h2>Sent invitations</h2>{sent.map(item => <div className="om-list-row" key={item.id}><div><strong>{item.userName}</strong><div className="text-muted small">{item.userHeadline || 'OMSeek member'}</div></div><button className="btn btn-outline-secondary btn-sm" onClick={() => cancel(item.id)}>Withdraw</button></div>)}</section>}
      <section className="om-panel mb-3"><div className="d-flex justify-content-between align-items-center"><h2>People you may know</h2><span className="text-muted small">{suggestions.length} suggestions</span></div><div className="row g-3">{suggestions.map(person => <div className="col-sm-6 col-lg-4" key={person.id}><div className="border rounded-3 p-3 h-100"><ProfileAvatar imageId={person.profilePictureId} name={person.fullName} size={48} className="mb-2" /><strong className="d-block">{person.fullName}</strong><span className="text-muted small d-block mb-2">{person.headline || 'Professional'} · {person.mutualConnections || 0} mutual connections</span><div className="d-flex gap-2 flex-wrap">{person.profileSlug && <Link className="btn btn-outline-secondary btn-sm" to={`/public/profile/${person.profileSlug}`}>View profile</Link>}<button className="btn btn-primary btn-sm" onClick={() => sendRequest(person.id)}>Connect</button></div></div></div>)}</div>{!suggestions.length && <p className="text-muted mb-0">No suggestions right now. Try searching for people by name or skill.</p>}</section>
      <section className="om-panel"><h2>Connections ({connections.length})</h2>{connections.length ? <div className="row g-3">{connections.map(person => <div className="col-sm-6 col-lg-4" key={person.id}><div className="border rounded-3 p-3 h-100"><div className="d-flex align-items-center gap-2 mb-2"><ProfileAvatar imageId={person.userProfilePictureId} name={person.userName} size={44} /><strong>{person.userName}</strong></div><span className="text-muted small d-block mb-2">{person.userHeadline || 'Professional'}</span>{person.userProfileSlug && <Link to={`/public/profile/${person.userProfileSlug}`} className="btn btn-outline-primary btn-sm">View profile</Link>}</div></div>)}</div> : <p className="text-muted mb-0">No connections yet. Send a few connection requests to get started.</p>}</section>
    </>}</div>;
}
