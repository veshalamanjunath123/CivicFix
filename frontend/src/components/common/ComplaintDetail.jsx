import { useEffect, useState } from 'react';
import { complaintApi } from '../../api/complaintApi';
import { StatusBadge, PriorityBadge } from './StatusBadge';
import { Loader, Alert, EmptyState } from './Feedback';

/**
 * Shared complaint detail view used by citizen, staff and admin pages.
 * Fetches complaint + history + comments once, then renders role-aware
 * action panels via the `actions` prop (each role page supplies its own).
 *
 * props:
 *   complaintId
 *   onChanged()      — called after any action mutates the complaint
 *   actions          — React node rendered under the status card
 *   showCitizenInfo  — admin/staff see citizen name; citizens don't need it
 */
export default function ComplaintDetail({ complaintId, onChanged, actions, showCitizenInfo, onComplaint }) {
  const [complaint, setComplaint] = useState(null);
  const [history, setHistory] = useState([]);
  const [comments, setComments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = () => {
    setLoading(true);
    setError('');
    Promise.all([
      complaintApi.getById(complaintId),
      complaintApi.history(complaintId),
      complaintApi.comments(complaintId),
    ])
      .then(([c, h, cm]) => {
        setComplaint(c);
        setHistory(h);
        setComments(cm);
        onComplaint?.(c); // let the parent page see status for action buttons
      })
      .catch((e) => setError(e.message))
      .finally(() => setLoading(false));
  };

  useEffect(load, [complaintId]); // eslint-disable-line react-hooks/exhaustive-deps

  const refresh = () => {
    load();
    onChanged?.();
  };

  if (loading) return <Loader text="Loading complaint…" />;
  if (error) return <Alert>{error}</Alert>;
  if (!complaint) return <EmptyState title="Complaint not found" />;

  const isOverdue =
    complaint.slaDueAt &&
    new Date(complaint.slaDueAt) < new Date() &&
    !['RESOLVED', 'CITIZEN_CONFIRMED', 'REJECTED'].includes(complaint.status);

  return (
    <div className="detail-layout">
      <div className="detail-main">
        {/* Header card */}
        <div className="card">
          <div className="detail-header">
            <div>
              <h2>{complaint.complaintCode}</h2>
              <p className="muted">{complaint.category} · {complaint.location}</p>
            </div>
            <div className="detail-badges">
              <StatusBadge status={complaint.status} />
              <PriorityBadge priority={complaint.priority} />
              {isOverdue && <span className="badge badge-red">OVERDUE</span>}
            </div>
          </div>
          <dl className="detail-grid">
            <div><dt>Description</dt><dd>{complaint.description}</dd></div>
            <div><dt>Submitted</dt><dd>{formatDate(complaint.createdAt)}</dd></div>
            <div><dt>Priority</dt><dd>{complaint.priority}</dd></div>
            <div><dt>Status</dt><dd>{complaint.status?.replace(/_/g, ' ')}</dd></div>
            {showCitizenInfo && <div><dt>Citizen</dt><dd>{complaint.citizenName || '—'}</dd></div>}
            <div><dt>Department</dt><dd>{complaint.departmentName || 'Not yet assigned'}</dd></div>
            {complaint.slaDueAt && (
              <div><dt>SLA due</dt><dd className={isOverdue ? 'text-danger' : ''}>{formatDate(complaint.slaDueAt)}</dd></div>
            )}
            {complaint.resolutionRemarks && (
              <div><dt>Resolution remarks</dt><dd>{complaint.resolutionRemarks}</dd></div>
            )}
          </dl>
        </div>

        {/* Attachments — served through the authorized download endpoint.
            The img/link requests carry the session cookie automatically. */}
        {complaint.attachments?.length > 0 && (
          <div className="card">
            <h3>Attachments</h3>
            <div className="attachment-grid">
              {complaint.attachments.map((a) => (
                <a key={a.id} href={a.url} target="_blank" rel="noreferrer" className="attachment-thumb">
                  <img src={a.url} alt={a.fileType} loading="lazy" />
                  <span>{a.fileType}</span>
                </a>
              ))}
            </div>
          </div>
        )}

        {/* Role-specific action buttons (review/assign/start work/confirm…) */}
        {actions}

        {/* Comments */}
        <div className="card">
          <h3>Comments</h3>
          {comments.length === 0 && <p className="muted">No comments yet.</p>}
          <ul className="comment-list">
            {comments.map((cm) => (
              <li key={cm.id} className="comment-item">
                <div className="comment-meta">
                  <strong>{cm.authorName}</strong>
                  <span className="badge badge-gray">{cm.authorRole}</span>
                  <span className="muted">{formatDate(cm.createdAt)}</span>
                </div>
                <p>{cm.message}</p>
              </li>
            ))}
          </ul>
          <CommentForm complaintId={complaintId} onAdded={refresh} />
        </div>
      </div>

      {/* Timeline */}
      <aside className="detail-side">
        <div className="card">
          <h3>History</h3>
          {history.length === 0 && <p className="muted">No history yet.</p>}
          <ul className="timeline">
            {history.map((h) => (
              <li key={h.id}>
                <span className="timeline-dot" />
                <div>
                  <strong>{h.toStatus?.replace(/_/g, ' ')}</strong>
                  {h.fromStatus && h.fromStatus !== h.toStatus && (
                    <span className="muted"> from {h.fromStatus.replace(/_/g, ' ')}</span>
                  )}
                  <div className="muted small">
                    {h.changedByName} · {formatDate(h.createdAt)}
                  </div>
                  {h.remarks && <div className="small">{h.remarks}</div>}
                </div>
              </li>
            ))}
          </ul>
        </div>
      </aside>
    </div>
  );
}

function CommentForm({ complaintId, onAdded }) {
  const [message, setMessage] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  const submit = async (e) => {
    e.preventDefault();
    if (!message.trim()) return;
    setBusy(true);
    setError('');
    try {
      await complaintApi.addComment(complaintId, message.trim());
      setMessage('');
      onAdded();
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <form className="comment-form" onSubmit={submit}>
      {error && <Alert>{error}</Alert>}
      <textarea
        rows={2} maxLength={1000} required
        placeholder="Add a comment…"
        value={message}
        onChange={(e) => setMessage(e.target.value)}
      />
      <button className="btn btn-primary" disabled={busy || !message.trim()}>
        {busy ? 'Posting…' : 'Post comment'}
      </button>
    </form>
  );
}

export function formatDate(iso) {
  if (!iso) return '—';
  return new Date(iso).toLocaleString(undefined, {
    year: 'numeric', month: 'short', day: 'numeric',
    hour: '2-digit', minute: '2-digit',
  });
}
