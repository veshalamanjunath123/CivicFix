import { useEffect, useState } from 'react';
import { useParams } from 'react-router-dom';
import { adminApi } from '../../api/adminApi';
import { complaintApi } from '../../api/complaintApi';
import ComplaintDetail from '../../components/common/ComplaintDetail';
import { Modal, Alert } from '../../components/common/Feedback';
import {
  Eye, BadgeCheck, XCircle, UserPlus, Flag,
} from 'lucide-react';

const PRIORITIES = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'];

/**
 * Admin complaint detail — lifecycle actions driven by TransitionRules:
 *   SUBMITTED      -> Review, Reject
 *   UNDER_REVIEW   -> Verify, Reject
 *   VERIFIED       -> Assign (department + optional staff + priority)
 *   REOPENED       -> Assign again
 *   non-terminal   -> Change priority
 * Buttons mirror backend rules; the backend remains the authority.
 */
export default function AdminComplaintDetails() {
  const { id } = useParams();
  const [complaint, setComplaint] = useState(null);
  const [modal, setModal] = useState(null); // 'reject' | 'assign' | 'priority' | null
  const [reason, setReason] = useState('');
  const [departments, setDepartments] = useState([]);
  const [staff, setStaff] = useState([]);
  const [assignForm, setAssignForm] = useState({ departmentId: '', staffId: '', priority: '' });
  const [priority, setPriority] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    adminApi.departments().then(setDepartments).catch(() => {});
    adminApi.staff().then(setStaff).catch(() => {});
  }, []);

  const refreshComplaint = () => {
    // ComplaintDetail fetches via /api/complaints/{id} which admins can access.
    complaintApi.getById(id).then(setComplaint).catch(() => {});
  };

  const status = complaint?.status;
  const terminal = ['RESOLVED', 'CITIZEN_CONFIRMED', 'REJECTED'].includes(status);

  const run = async (fn, closeModal = true) => {
    setBusy(true); setError('');
    try {
      await fn();
      if (closeModal) setModal(null);
      refreshComplaint();
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  };

  // Staff list filtered to the chosen department for the assign form.
  const staffForDept = assignForm.departmentId
    ? staff.filter((s) => String(s.departmentId) === String(assignForm.departmentId))
    : [];

  const actions = (
    <div className="card action-card">
      <h3>Admin actions</h3>
      {error && <Alert>{error}</Alert>}
      <div className="action-row">
        {status === 'SUBMITTED' && (
          <button className="btn btn-primary" disabled={busy}
                  onClick={() => run(() => adminApi.review(id))}>
            <Eye size={16} /> Mark under review
          </button>
        )}
        {status === 'UNDER_REVIEW' && (
          <button className="btn btn-success" disabled={busy}
                  onClick={() => run(() => adminApi.verify(id))}>
            <BadgeCheck size={16} /> Verify complaint
          </button>
        )}
        {(status === 'SUBMITTED' || status === 'UNDER_REVIEW') && (
          <button className="btn btn-danger" onClick={() => { setModal('reject'); setReason(''); setError(''); }}>
            <XCircle size={16} /> Reject
          </button>
        )}
        {(status === 'VERIFIED' || status === 'REOPENED') && (
          <button className="btn btn-primary" onClick={() => { setModal('assign'); setAssignForm({ departmentId: '', staffId: '', priority: '' }); setError(''); }}>
            <UserPlus size={16} /> Assign
          </button>
        )}
        {!terminal && status !== 'SUBMITTED' && (
          <button className="btn btn-secondary" onClick={() => { setModal('priority'); setPriority(complaint.priority || 'MEDIUM'); setError(''); }}>
            <Flag size={16} /> Change priority
          </button>
        )}
      </div>
    </div>
  );

  return (
    <>
      <ComplaintDetail
        complaintId={id}
        onChanged={refreshComplaint}
        onComplaint={setComplaint}
        showCitizenInfo
        actions={actions}
      />

      {/* Reject modal */}
      <Modal open={modal === 'reject'} onClose={() => setModal(null)} title="Reject complaint">
        <p>A reason is required — the citizen will see it.</p>
        <textarea rows={3} maxLength={500} required
                  placeholder="e.g. Duplicate report / not a civic issue / invalid location"
                  value={reason} onChange={(e) => setReason(e.target.value)} />
        {error && <Alert>{error}</Alert>}
        <div className="modal-actions">
          <button className="btn btn-secondary" onClick={() => setModal(null)}>Cancel</button>
          <button className="btn btn-danger" disabled={busy || !reason.trim()}
                  onClick={() => run(() => adminApi.reject(id, reason.trim()))}>
            {busy ? 'Rejecting…' : 'Reject complaint'}
          </button>
        </div>
      </Modal>

      {/* Assign modal */}
      <Modal open={modal === 'assign'} onClose={() => setModal(null)} title="Assign complaint" wide>
        <div className="form-grid">
          <label>
            Department *
            <select value={assignForm.departmentId}
                    onChange={(e) => setAssignForm({ ...assignForm, departmentId: e.target.value, staffId: '' })}>
              <option value="">Select department…</option>
              {departments.filter((d) => d.isActive).map((d) => (
                <option key={d.id} value={d.id}>{d.name}</option>
              ))}
            </select>
          </label>
          <label>
            Staff member (optional)
            <select value={assignForm.staffId}
                    onChange={(e) => setAssignForm({ ...assignForm, staffId: e.target.value })}
                    disabled={!assignForm.departmentId}>
              <option value="">Department queue only</option>
              {staffForDept.filter((s) => s.isActive).map((s) => (
                <option key={s.id} value={s.id}>{s.name} ({s.email})</option>
              ))}
            </select>
            <small className="muted">Only active staff of the chosen department are listed.</small>
          </label>
          <label>
            Priority override (optional)
            <select value={assignForm.priority}
                    onChange={(e) => setAssignForm({ ...assignForm, priority: e.target.value })}>
              <option value="">Keep current ({complaint?.priority})</option>
              {PRIORITIES.map((p) => <option key={p} value={p}>{p}</option>)}
            </select>
          </label>
        </div>
        {error && <Alert>{error}</Alert>}
        <div className="modal-actions">
          <button className="btn btn-secondary" onClick={() => setModal(null)}>Cancel</button>
          <button className="btn btn-primary" disabled={busy || !assignForm.departmentId}
                  onClick={() => run(() => adminApi.assign(id, {
                    departmentId: Number(assignForm.departmentId),
                    staffId: assignForm.staffId ? Number(assignForm.staffId) : null,
                    priority: assignForm.priority || null,
                  }))}>
            {busy ? 'Assigning…' : 'Assign'}
          </button>
        </div>
      </Modal>

      {/* Priority modal */}
      <Modal open={modal === 'priority'} onClose={() => setModal(null)} title="Change priority">
        <p>Current: <strong>{complaint?.priority}</strong>. The SLA deadline is recalculated
           from now using the new priority (CRITICAL 1d · HIGH 3d · MEDIUM 7d · LOW 14d).</p>
        <select value={priority} onChange={(e) => setPriority(e.target.value)}>
          {PRIORITIES.map((p) => <option key={p} value={p}>{p}</option>)}
        </select>
        {error && <Alert>{error}</Alert>}
        <div className="modal-actions">
          <button className="btn btn-secondary" onClick={() => setModal(null)}>Cancel</button>
          <button className="btn btn-primary" disabled={busy}
                  onClick={() => run(() => adminApi.updatePriority(id, priority))}>
            {busy ? 'Updating…' : 'Update priority'}
          </button>
        </div>
      </Modal>
    </>
  );
}
