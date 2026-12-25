import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { staffApi } from '../../api/staffApi';
import { StatusBadge, PriorityBadge } from '../../components/common/StatusBadge';
import { Loader, Alert, EmptyState } from '../../components/common/Feedback';
import { formatDate } from '../../components/common/ComplaintDetail';

/** All complaints assigned to the logged-in staff member (no pagination on
 *  the backend endpoint — the list is already scoped to this user). */
export default function AssignedComplaints() {
  const [items, setItems] = useState([]);
  const [statusFilter, setStatusFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    setLoading(true);
    staffApi.assignments()
      .then(setItems)
      .catch((e) => setError(e.message))
      .finally(() => setLoading(false));
  }, []);

  const filtered = statusFilter ? items.filter((c) => c.status === statusFilter) : items;
  const now = new Date();

  return (
    <div>
      <div className="page-header">
        <div>
          <h1>My assignments</h1>
          <p className="muted">{filtered.length} complaint(s)</p>
        </div>
        <select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)}>
          <option value="">All statuses</option>
          {['ASSIGNED', 'IN_PROGRESS', 'RESOLVED', 'REOPENED'].map((s) => (
            <option key={s} value={s}>{s.replace(/_/g, ' ')}</option>
          ))}
        </select>
      </div>

      <div className="card">
        {loading ? <Loader /> : error ? <Alert>{error}</Alert> : filtered.length === 0 ? (
          <EmptyState title="No assignments" message="Nothing is assigned to you right now." />
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Code</th><th>Category</th><th>Location</th>
                  <th>Status</th><th>Priority</th><th>SLA due</th><th></th>
                </tr>
              </thead>
              <tbody>
                {filtered.map((c) => {
                  const overdue = c.slaDueAt && new Date(c.slaDueAt) < now &&
                    !['RESOLVED', 'CITIZEN_CONFIRMED', 'REJECTED'].includes(c.status);
                  return (
                    <tr key={c.id}>
                      <td><Link to={`/staff/assignments/${c.id}`}>{c.complaintCode}</Link></td>
                      <td>{c.category?.replace(/_/g, ' ')}</td>
                      <td>{c.location}</td>
                      <td>
                        <StatusBadge status={c.status} />
                        {overdue && <span className="badge badge-red">OVERDUE</span>}
                      </td>
                      <td><PriorityBadge priority={c.priority} /></td>
                      <td>{c.slaDueAt ? formatDate(c.slaDueAt) : '—'}</td>
                      <td><Link className="link" to={`/staff/assignments/${c.id}`}>Open →</Link></td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}
