import { useEffect, useState } from 'react';
import { adminApi } from '../../api/adminApi';
import { Loader, Alert, EmptyState, Modal, ConfirmDialog } from '../../components/common/Feedback';
import { Plus, Pencil, Power } from 'lucide-react';

/**
 * Staff account management — create staff (BCrypt password set server-side,
 * role forced to STAFF), edit profile/department, activate/deactivate,
 * and view workload. Passwords/hashes are never returned by the API.
 */
export default function ManageStaff() {
  const [items, setItems] = useState([]);
  const [departments, setDepartments] = useState([]);
  const [workload, setWorkload] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [modal, setModal] = useState(null); // 'create' | {edit: staff} | null
  const [form, setForm] = useState({ name: '', email: '', password: '', phone: '', departmentId: '' });
  const [toggleTarget, setToggleTarget] = useState(null);
  const [busy, setBusy] = useState(false);

  const load = () => {
    setLoading(true);
    Promise.all([adminApi.staff(), adminApi.departments(), adminApi.staffWorkload()])
      .then(([s, d, w]) => { setItems(s); setDepartments(d); setWorkload(w); })
      .catch((e) => setError(e.message))
      .finally(() => setLoading(false));
  };

  useEffect(load, []);

  const deptName = (id) => departments.find((d) => d.id === id)?.name || '—';
  const workloadFor = (staffId) => workload.find((w) => w.staffId === staffId);

  const openCreate = () => {
    setForm({ name: '', email: '', password: '', phone: '', departmentId: '' });
    setModal('create');
  };
  const openEdit = (s) => {
    setForm({ name: s.name, email: s.email, password: '', phone: s.phone || '', departmentId: s.departmentId || '' });
    setModal({ edit: s });
  };

  const save = async (e) => {
    e.preventDefault();
    setBusy(true); setError('');
    try {
      if (modal === 'create') {
        await adminApi.createStaff({
          name: form.name, email: form.email, password: form.password,
          phone: form.phone || null, departmentId: Number(form.departmentId),
        });
      } else {
        await adminApi.updateStaff(modal.edit.id, {
          name: form.name, phone: form.phone || null,
          departmentId: form.departmentId ? Number(form.departmentId) : null,
        });
      }
      setModal(null);
      load();
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  };

  const toggleActive = async () => {
    setBusy(true); setError('');
    try {
      await adminApi.setStaffActive(toggleTarget.id, !toggleTarget.isActive);
      setToggleTarget(null);
      load();
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div>
      <div className="page-header">
        <div>
          <h1>Staff members</h1>
          <p className="muted">{items.length} staff account(s)</p>
        </div>
        <button className="btn btn-primary" onClick={openCreate}>
          <Plus size={16} /> New staff account
        </button>
      </div>

      {error && <Alert>{error}</Alert>}

      <div className="card">
        {loading ? <Loader /> : items.length === 0 ? (
          <EmptyState title="No staff" message="Create staff accounts to assign complaints." />
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr><th>Name</th><th>Email</th><th>Department</th><th>Workload</th><th>Status</th><th></th></tr>
              </thead>
              <tbody>
                {items.map((s) => {
                  const w = workloadFor(s.id);
                  return (
                    <tr key={s.id}>
                      <td><strong>{s.name}</strong></td>
                      <td>{s.email}</td>
                      <td>{deptName(s.departmentId)}</td>
                      <td>{w ? `${w.totalAssigned} assigned · ${w.inProgress} active` : '—'}</td>
                      <td>
                        <span className={`badge ${s.isActive ? 'badge-green' : 'badge-gray'}`}>
                          {s.isActive ? 'Active' : 'Inactive'}
                        </span>
                      </td>
                      <td className="row-actions">
                        <button className="icon-btn" title="Edit" onClick={() => openEdit(s)}><Pencil size={16} /></button>
                        <button className="icon-btn" title={s.isActive ? 'Deactivate' : 'Activate'}
                                onClick={() => setToggleTarget(s)}>
                          <Power size={16} />
                        </button>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>

      <Modal open={modal !== null} onClose={() => setModal(null)}
             title={modal === 'create' ? 'New staff account' : 'Edit staff member'} wide>
        <form onSubmit={save}>
          <div className="form-grid">
            <label>Full name *
              <input required maxLength={120} value={form.name}
                     onChange={(e) => setForm({ ...form, name: e.target.value })} />
            </label>
            {modal === 'create' && (
              <label>Email *
                <input type="email" required value={form.email}
                       onChange={(e) => setForm({ ...form, email: e.target.value })} />
              </label>
            )}
            <label>Phone
              <input maxLength={20} value={form.phone}
                     onChange={(e) => setForm({ ...form, phone: e.target.value })} />
            </label>
            <label>Department *
              <select required value={form.departmentId}
                      onChange={(e) => setForm({ ...form, departmentId: e.target.value })}>
                <option value="">Select department…</option>
                {departments.filter((d) => d.isActive || String(d.id) === String(form.departmentId))
                  .map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
              </select>
            </label>
            {modal === 'create' && (
              <label>Password * (min 8 characters)
                <input type="password" required minLength={8} autoComplete="new-password"
                       value={form.password}
                       onChange={(e) => setForm({ ...form, password: e.target.value })} />
              </label>
            )}
          </div>
          {error && <Alert>{error}</Alert>}
          <div className="modal-actions">
            <button type="button" className="btn btn-secondary" onClick={() => setModal(null)}>Cancel</button>
            <button className="btn btn-primary" disabled={busy}>
              {busy ? 'Saving…' : 'Save'}
            </button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={toggleTarget !== null}
        onClose={() => setToggleTarget(null)}
        onConfirm={toggleActive}
        title={toggleTarget?.isActive ? 'Deactivate staff' : 'Activate staff'}
        message={toggleTarget?.isActive
          ? `Deactivate ${toggleTarget?.name}? They will be logged out and cannot receive new assignments.`
          : `Reactivate ${toggleTarget?.name}?`}
        confirmLabel={toggleTarget?.isActive ? 'Deactivate' : 'Activate'}
        danger={toggleTarget?.isActive}
      />
    </div>
  );
}
