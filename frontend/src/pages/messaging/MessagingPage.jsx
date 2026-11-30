import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import api from '../../services/api';

export default function MessagingPage() {
  const { user } = useAuth();
  const [conversations, setConversations] = useState([]);
  const [selected, setSelected] = useState(null);
  const [messages, setMessages] = useState([]);
  const [participantId, setParticipantId] = useState('');
  const [recipientQuery, setRecipientQuery] = useState('');
  const [recipients, setRecipients] = useState([]);
  const [draft, setDraft] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [sending, setSending] = useState(false);
  const [attachment, setAttachment] = useState(null);

  const loadConversations = useCallback(async () => {
    try {
      const response = await api.get('/user/conversations');
      setConversations(response.data.data?.conversations || []);
    } catch {
      setError('Could not load conversations. Please sign in again and retry.');
    } finally {
      setLoading(false);
    }
  }, []);

  const loadMessages = useCallback(async (conversationId) => {
    try {
      const [response] = await Promise.all([
        api.get(`/user/conversations/${conversationId}/messages`),
        api.patch(`/user/conversations/${conversationId}/read`)
      ]);
      setMessages((response.data.data?.messages || []).slice().reverse());
      setError('');
    } catch {
      setError('Could not load this conversation.');
    }
  }, []);

  useEffect(() => {
    loadConversations();
  }, [loadConversations]);

  useEffect(() => {
    if (recipientQuery.trim().length < 2) { setRecipients([]); return undefined; }
    let active = true;
    const timer = window.setTimeout(async () => {
      try {
        const response = await api.get('/user/search', { params: { q: recipientQuery, type: 'PEOPLE', size: 10 } });
        if (active) setRecipients(response.data.data?.users || []);
      } catch { if (active) setRecipients([]); }
    }, 250);
    return () => { active = false; window.clearTimeout(timer); };
  }, [recipientQuery]);

  useEffect(() => {
    if (!selected) return undefined;
    loadMessages(selected.id);
    const timer = window.setInterval(() => loadMessages(selected.id), 5000);
    return () => window.clearInterval(timer);
  }, [selected, loadMessages]);

  const startConversation = async (event) => {
    event.preventDefault();
    setError('');
    try {
      const response = await api.post('/user/conversations', { participantIds: [participantId.trim()] });
      const conversation = response.data.data;
      setSelected({ id: conversation.id, name: conversation.participants?.find(p => p.userId !== user?.id)?.userName || 'Conversation' });
      setParticipantId('');
      await loadConversations();
    } catch (requestError) {
      setError(requestError.response?.data?.message || 'Could not start a conversation. Check the user ID and connection permissions.');
    }
  };

  const openAttachment = async (fileId) => {
    try {
      const response = await api.post(`/user/files/${fileId}/signed-url`);
      const url = response.data.data?.url;
      if (url) window.open(url, '_blank', 'noopener,noreferrer');
      else setError('Could not create an attachment link.');
    } catch (requestError) {
      setError(requestError.response?.data?.message || 'Could not open this attachment.');
    }
  };

  const sendMessage = async (event) => {
    event.preventDefault();
    if ((!draft.trim() && !attachment) || !selected) return;
    setSending(true);
    try {
      let fileId = null;
      if (attachment) {
        const body = new FormData();
        body.append('file', attachment);
        body.append('category', 'PRIVATE');
        body.append('relatedEntityType', 'CONVERSATION');
        body.append('relatedEntityId', selected.id);
        const uploaded = await api.post('/user/files', body, { headers: { 'Content-Type': 'multipart/form-data' } });
        fileId = uploaded.data.data.id;
      }
      await api.post(`/user/conversations/${selected.id}/messages`, { content: draft.trim(), messageType: fileId ? 'FILE' : 'TEXT', fileId });
      setDraft('');
      setAttachment(null);
      await Promise.all([loadMessages(selected.id), loadConversations()]);
    } catch (requestError) {
      setError(requestError.response?.data?.message || 'Message could not be sent.');
    } finally {
      setSending(false);
    }
  };

  return (
    <section className="container py-4">
      <h1 className="h3 mb-4">Messages</h1>
      {error && <div className="alert alert-danger">{error}</div>}
      <div className="row g-3">
        <aside className="col-12 col-lg-4">
          <form className="card card-body mb-3" onSubmit={startConversation}>
            <label className="form-label" htmlFor="recipientQuery">Start a conversation</label>
            <input id="recipientQuery" className="form-control mb-2" value={recipientQuery} onChange={event => { setRecipientQuery(event.target.value); setParticipantId(''); }} placeholder="Search people by name" autoComplete="off" />
            {recipients.length > 0 && <div className="list-group mb-2">{recipients.map(recipient => <button key={recipient.id} type="button" className={`list-group-item list-group-item-action ${participantId === recipient.id ? 'active' : ''}`} onClick={() => { setParticipantId(recipient.id); setRecipientQuery(recipient.fullName); setRecipients([]); }}>{recipient.fullName}{recipient.headline ? ` · ${recipient.headline}` : ''}</button>)}</div>}
            <button className="btn btn-outline-primary" type="submit" disabled={!participantId}>Start</button>
          </form>
          <div className="list-group">
            {loading && <div className="list-group-item">Loading conversations…</div>}
            {!loading && conversations.length === 0 && <div className="list-group-item text-muted">No conversations yet. Open a member profile or enter their user ID above.</div>}
            {conversations.map(conversation => (
              <button key={conversation.id} type="button" className={`list-group-item list-group-item-action ${selected?.id === conversation.id ? 'active' : ''}`} onClick={() => setSelected(conversation)}>
                <span className="fw-semibold">{conversation.name || 'Conversation'}</span>
                {conversation.updatedAt && <small className="d-block">{new Date(conversation.updatedAt).toLocaleString()}</small>}
              </button>
            ))}
          </div>
        </aside>
        <div className="col-12 col-lg-8">
          <div className="card h-100">
            <div className="card-header fw-semibold">{selected?.name || 'Choose a conversation'}</div>
            <div className="card-body" style={{ minHeight: 320, maxHeight: '60vh', overflowY: 'auto' }}>
              {selected && messages.length === 0 && <p className="text-muted">No messages yet. Send the first message below.</p>}
              {messages.map(message => (
                <div key={message.id} className={`mb-3 ${message.senderId === user?.id ? 'text-end' : ''}`}>
                  <div className={`d-inline-block rounded px-3 py-2 ${message.senderId === user?.id ? 'bg-primary text-white' : 'bg-light'}`}>
                    <div>{message.content}</div>
                    {message.fileId && <button type="button" className={`btn btn-link p-0 d-block ${message.senderId === user?.id ? 'text-white' : ''}`} onClick={() => openAttachment(message.fileId)}>Open attachment</button>}
                    <small className={message.senderId === user?.id ? 'text-white-50' : 'text-muted'}>{message.senderName} · {message.createdAt ? new Date(message.createdAt).toLocaleTimeString() : ''}</small>
                  </div>
                </div>
              ))}
            </div>
            {selected && <form className="card-footer d-flex flex-wrap gap-2" onSubmit={sendMessage}>
              <input className="form-control flex-grow-1" value={draft} onChange={event => setDraft(event.target.value)} placeholder="Write a message…" aria-label="Message" />
              <input type="file" className="form-control" style={{ maxWidth: 220 }} onChange={event => setAttachment(event.target.files?.[0] || null)} aria-label="Attach file" />
              <button className="btn btn-primary" type="submit" disabled={sending || (!draft.trim() && !attachment)}>{sending ? 'Sending…' : 'Send'}</button>
            </form>}
          </div>
        </div>
      </div>
      <p className="small text-muted mt-3">To start a conversation, use the recipient’s account ID from their public profile or a company directory.</p>
      <Link className="visually-hidden" to="/network">Network</Link>
    </section>
  );
}
