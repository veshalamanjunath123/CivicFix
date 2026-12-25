import { useEffect, useState } from 'react';
import { adminApi } from '../../api/adminApi';
import { Loader, Alert, EmptyState, Modal, ConfirmDialog } from '../../components/common/Feedback';
import { Plus, Pencil, Power } from 'lucide-react';

/** Department CRUD — create, edit, activate/deactivate. No delete (backend
 *  preserves history; deactivation blocks new assignments). */
export default function ManageDepartments() {
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [modal, setModal] = useState(null);       // 'create' | {edit: dept} | null
  const [form, setForm] = useState({ name: '', description: '' });
  const [deactivateTarget, setDeactivateTarget] = useState(null);
  const [busy, setBusy] = useState(false);

  const load = () => {
    setLoading(true);
    adminApi.departments()
      .then(setItems)
      .catch((e) => setError(e.message))
      .finally(() => setLoading(false));
  };

  useEffect(load, []);

  const openCreate = () => { setForm({ name: '', description: '' }); setModal('create'); };
  const openEdit = (d) => { setForm({ name: d.name, description: d.description || '' }); setModal({ edit: d }); };

  const save = async (e) => {
    e.preventDefault();
    setBusy(true); setError('');
    try {
      if (modal === 'create') {
        await adminApi.createDepartment(form);
      } else {
        await adminApi.updateDepartment(modal.edit.id, form);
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
    const d = deactivateTarget;
    setBusy(true); setError('');
    try {
      await adminApi.setDepartmentActive(d.id, !d.isActive);
      setDeactivateTarget(null);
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
          <h1>Departments</h1>
          <p className="muted">{items.length} department(s)</p>
        </div>
        <button className="btn btn-primary" onClick={openCreate}>
          <Plus size={16} /> New department
        </button>
      </div>

      {error && <Alert>{error}</Alert>}

      <div className="card">
        {loading ? <Loader /> : items.length === 0 ? (
          <EmptyState title="No departments" message="Create one to start assigning complaints." />
        ) : (
          <div className="table-wrap">
            <table>
              <thead><tr><th>Name</th><th>Description</th><th>Status</th><th></th></tr></thead>
              <tbody>
                {items.map((d) => (
                  <tr key={d.id}>
                    <td><strong>{d.name}</strong></td>
                    <td>{d.description || '—'}</td>
                    <td>
                      <span className={`badge ${d.isActive ? 'badge-green' : 'badge-gray'}`}>
                        {d.isActive ? 'Active' : 'Inactive'}
                      </span>
                    </td>
                    <td className="row-actions">
                      <button className="icon-btn" title="Edit" onClick={() => openEdit(d)}><Pencil size={16} /></button>
                      <button className="icon-btn" title={d.isActive ? 'Deactivate' : 'Activate'}
                              onClick={() => setDeactivateTarget(d)}>
                        <Power size={16} />
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      <Modal open={modal !== null} onClose={() => setModal(null)}
             title={modal === 'create' ? 'New department' : 'Edit department'}>
        <form onSubmit={save}>
          <label>Name *
            <input required maxLength={120} value={form.name}
                   onChange={(e) => setForm({ ...form, name: e.target.value })} />
          </label>
          <label>Description
            <textarea rows={2} maxLength={255} value={form.description}
                      onChange={(e) => setForm({ ...form, description: e.target.value })} />
          </label>
          {error && <Alert>{error}</Alert>}
          <div className="modal-actions">
            <button type="button" className="btn btn-secondary" onClick={() => setModal(null)}>Cancel</button>
            <button className="btn btn-primary" disabled={busy || !form.name.trim()}>
              {busy ? 'Saving…' : 'Save'}
            </button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={deactivateTarget !== null}
        onClose={() => setDeactivateTarget(null)}
        onConfirm={toggleActive}
        title={deactivateTarget?.isActive ? 'Deactivate department' : 'Activate department'}
        message={deactivateTarget?.isActive
          ? `Deactivate "${deactivateTarget?.name}"? New complaints can no longer be assigned to it, but history is preserved.`
          : `Reactivate "${deactivateTarget?.name}"?`}
        confirmLabel={deactivateTarget?.isActive ? 'Deactivate' : 'Activate'}
        danger={deactivateTarget?.isActive}
      />
    </div>
  );
}
