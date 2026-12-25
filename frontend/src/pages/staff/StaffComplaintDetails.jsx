import { useState } from 'react';
import { useParams } from 'react-router-dom';
import { staffApi } from '../../api/staffApi';
import ComplaintDetail from '../../components/common/ComplaintDetail';
import { Modal, Alert } from '../../components/common/Feedback';
import { PlayCircle, CheckCircle2, Image as ImageIcon } from 'lucide-react';

const ALLOWED_TYPES = ['image/jpeg', 'image/png', 'image/gif', 'image/webp'];
const MAX_SIZE = 5 * 1024 * 1024;

/**
 * Staff complaint detail — the shared detail view plus work actions:
 *   ASSIGNED   -> "Start work"   (requires a work-start photo)
 *   IN_PROGRESS-> "Complete work"(requires completion photo + remarks)
 * The backend enforces assignment ownership and lifecycle transitions;
 * the buttons simply mirror those rules for UX.
 */
export default function StaffComplaintDetails() {
  const { complaintId } = useParams();
  const [complaint, setComplaint] = useState(null);
  const [modal, setModal] = useState(null); // 'start' | 'complete' | null
  const [proof, setProof] = useState(null);
  const [remarks, setRemarks] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  const refreshComplaint = () => {
    staffApi.assignmentDetail(complaintId).then(setComplaint).catch(() => {});
  };

  const canStart = complaint?.status === 'ASSIGNED';
  const canComplete = complaint?.status === 'IN_PROGRESS';

  const pickProof = (e) => {
    const file = e.target.files?.[0];
    if (!file) { setProof(null); return; }
    if (!ALLOWED_TYPES.includes(file.type) || file.size > MAX_SIZE) {
      setError('Photo must be JPG/PNG/GIF/WebP and under 5MB');
      e.target.value = '';
      return;
    }
    setError('');
    setProof(file);
  };

  const submitWork = async () => {
    if (!proof) { setError('A photo is required'); return; }
    if (modal === 'complete' && !remarks.trim()) { setError('Resolution remarks are required'); return; }
    setBusy(true); setError('');
    try {
      if (modal === 'start') {
        await staffApi.startWork(complaintId, proof);
      } else {
        await staffApi.completeWork(complaintId, proof, remarks.trim());
      }
      setModal(null); setProof(null); setRemarks('');
      refreshComplaint();
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      {error && <Alert>{error}</Alert>}
      <ComplaintDetail
        complaintId={complaintId}
        onChanged={refreshComplaint}
        onComplaint={setComplaint}
        showCitizenInfo
        actions={
          (canStart || canComplete) ? (
            <div className="card action-card">
              <h3>Work management</h3>
              {canStart && (
                <button className="btn btn-primary" onClick={() => { setModal('start'); setProof(null); setError(''); }}>
                  <PlayCircle size={16} /> Start work
                </button>
              )}
              {canComplete && (
                <button className="btn btn-success" onClick={() => { setModal('complete'); setProof(null); setRemarks(''); setError(''); }}>
                  <CheckCircle2 size={16} /> Mark work complete
                </button>
              )}
            </div>
          ) : null
        }
      />

      <Modal open={modal !== null} onClose={() => setModal(null)}
             title={modal === 'start' ? 'Start work' : 'Complete work'}>
        <p className="muted">
          {modal === 'start'
            ? 'Upload a photo of the site before starting work.'
            : 'Upload a photo proving the work is done and describe what was fixed.'}
        </p>
        <label>
          Proof photo *
          <div className="file-picker">
            <label className="file-btn">
              <ImageIcon size={16} /> Choose photo
              <input type="file" accept="image/jpeg,image/png,image/gif,image/webp"
                     onChange={pickProof} hidden />
            </label>
            {proof && <span className="file-name">{proof.name}</span>}
          </div>
        </label>
        {modal === 'complete' && (
          <label>
            Resolution remarks *
            <textarea rows={3} maxLength={1000} required
                      placeholder="What work was done? Materials used? Anything the citizen should know?"
                      value={remarks} onChange={(e) => setRemarks(e.target.value)} />
          </label>
        )}
        {error && <Alert>{error}</Alert>}
        <div className="modal-actions">
          <button className="btn btn-secondary" onClick={() => setModal(null)}>Cancel</button>
          <button className="btn btn-primary" disabled={busy} onClick={submitWork}>
            {busy ? 'Submitting…' : modal === 'start' ? 'Start work' : 'Complete work'}
          </button>
        </div>
      </Modal>
    </>
  );
}
