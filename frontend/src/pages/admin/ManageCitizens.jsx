import { useEffect, useState } from 'react';
import { adminApi } from '../../api/adminApi';
import { Loader, Alert, EmptyState, ConfirmDialog } from '../../components/common/Feedback';
import { Power } from 'lucide-react';

/** Citizen account management — view accounts and activate/deactivate.
 *  No deletion: complaint history must be preserved. */
export default function ManageCitizens() {
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [toggleTarget, setToggleTarget] = useState(null);

  const load = () => {
    setLoading(true);
    adminApi.citizens()
      .then(setItems)
      .catch((e) => setError(e.message))
      .finally(() => setLoading(false));
  };

  useEffect(load, []);

  const toggleActive = async () => {
    setError('');
    try {
      await adminApi.setCitizenActive(toggleTarget.id, !toggleTarget.isActive);
      setToggleTarget(null);
      load();
    } catch (err) {
      setError(err.message);
    }
  };

  return (
    <div>
      <div className="page-header">
        <div>
          <h1>Citizen accounts</h1>
          <p className="muted">{items.length} registered citizen(s)</p>
        </div>
      </div>

      {error && <Alert>{error}</Alert>}

      <div className="card">
        {loading ? <Loader /> : items.length === 0 ? (
          <EmptyState title="No citizens" />
        ) : (
          <div className="table-wrap">
            <table>
              <thead><tr><th>Name</th><th>Email</th><th>Phone</th><th>Status</th><th></th></tr></thead>
              <tbody>
                {items.map((c) => (
                  <tr key={c.id}>
                    <td><strong>{c.name}</strong></td>
                    <td>{c.email}</td>
                    <td>{c.phone || '—'}</td>
                    <td>
                      <span className={`badge ${c.isActive ? 'badge-green' : 'badge-gray'}`}>
                        {c.isActive ? 'Active' : 'Inactive'}
                      </span>
                    </td>
                    <td className="row-actions">
                      <button className="icon-btn" title={c.isActive ? 'Deactivate' : 'Activate'}
                              onClick={() => setToggleTarget(c)}>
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

      <ConfirmDialog
        open={toggleTarget !== null}
        onClose={() => setToggleTarget(null)}
        onConfirm={toggleActive}
        title={toggleTarget?.isActive ? 'Deactivate citizen' : 'Activate citizen'}
        message={toggleTarget?.isActive
          ? `Deactivate ${toggleTarget?.name}? They will be unable to log in or submit complaints.`
          : `Reactivate ${toggleTarget?.name}?`}
        confirmLabel={toggleTarget?.isActive ? 'Deactivate' : 'Activate'}
        danger={toggleTarget?.isActive}
      />
    </div>
  );
}
