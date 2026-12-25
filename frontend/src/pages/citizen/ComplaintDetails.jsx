import { useState } from 'react';
import { useParams } from 'react-router-dom';
import { complaintApi } from '../../api/complaintApi';
import ComplaintDetail from '../../components/common/ComplaintDetail';
import { Modal, Alert } from '../../components/common/Feedback';
import { CheckCircle2, RotateCcw } from 'lucide-react';

/**
 * Citizen complaint detail — shows the shared detail view plus citizen-only
 * actions: confirm resolution (RESOLVED) and reopen (CITIZEN_CONFIRMED or
 * RESOLVED per backend lifecycle rules).
 */
export default function CitizenComplaintDetails() {
  const { id } = useParams();
  const [complaint, setComplaint] = useState(null);
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [reopenOpen, setReopenOpen] = useState(false);
  const [reopenReason, setReopenReason] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  const refreshComplaint = () => {
    complaintApi.getById(id).then(setComplaint).catch(() => {});
  };

  // ComplaintDetail reports the loaded complaint via onComplaint; refreshComplaint
  // re-fetches after confirm/reopen so the action buttons update.

  const canConfirm = complaint?.status === 'RESOLVED';
  const canReopen = complaint?.status === 'RESOLVED' || complaint?.status === 'CITIZEN_CONFIRMED';

  const doConfirm = async () => {
    setBusy(true); setError('');
    try {
      await complaintApi.confirm(id);
      setConfirmOpen(false);
      refreshComplaint();
    } catch (e) { setError(e.message); }
    finally { setBusy(false); }
  };

  const doReopen = async () => {
    setBusy(true); setError('');
    try {
      await complaintApi.reopen(id, reopenReason || null);
      setReopenOpen(false);
      setReopenReason('');
      refreshComplaint();
    } catch (e) { setError(e.message); }
    finally { setBusy(false); }
  };

  return (
    <>
      {error && <Alert>{error}</Alert>}
      <ComplaintDetail
        complaintId={id}
        onChanged={refreshComplaint}
        onComplaint={setComplaint}
        actions={
          (canConfirm || canReopen) ? (
            <div className="card action-card">
              <h3>Actions</h3>
              {canConfirm && (
                <button className="btn btn-success" onClick={() => setConfirmOpen(true)}>
                  <CheckCircle2 size={16} /> Confirm resolution
                </button>
              )}
              {canReopen && (
                <button className="btn btn-warning" onClick={() => setReopenOpen(true)}>
                  <RotateCcw size={16} /> Reopen complaint
                </button>
              )}
            </div>
          ) : null
        }
      />

      <Modal open={confirmOpen} onClose={() => setConfirmOpen(false)} title="Confirm resolution">
        <p>Are you sure the issue has been fixed? This closes the complaint.</p>
        <div className="modal-actions">
          <button className="btn btn-secondary" onClick={() => setConfirmOpen(false)}>Cancel</button>
          <button className="btn btn-success" disabled={busy} onClick={doConfirm}>
            {busy ? 'Confirming…' : 'Yes, it is fixed'}
          </button>
        </div>
      </Modal>

      <Modal open={reopenOpen} onClose={() => setReopenOpen(false)} title="Reopen complaint">
        <p>The issue is still not resolved. Tell us what remains:</p>
        <textarea
          rows={3} maxLength={500}
          placeholder="e.g. The pothole is still there / only partially filled"
          value={reopenReason}
          onChange={(e) => setReopenReason(e.target.value)}
        />
        <div className="modal-actions">
          <button className="btn btn-secondary" onClick={() => setReopenOpen(false)}>Cancel</button>
          <button className="btn btn-warning" disabled={busy} onClick={doReopen}>
            {busy ? 'Reopening…' : 'Reopen'}
          </button>
        </div>
      </Modal>
    </>
  );
}
