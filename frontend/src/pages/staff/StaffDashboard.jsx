import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { staffApi } from '../../api/staffApi';
import { useAuth } from '../../context/AuthContext';
import { StatusBadge, PriorityBadge } from '../../components/common/StatusBadge';
import { Loader, Alert, EmptyState } from '../../components/common/Feedback';
import { formatDate } from '../../components/common/ComplaintDetail';
import { ClipboardList, PlayCircle, CheckCircle2, AlertTriangle } from 'lucide-react';

/**
 * Staff dashboard — counts are computed from the real assignments list
 * returned by GET /api/staff/assignments (the backend has no staff stats
 * endpoint, so we derive them client-side from actual data).
 */
export default function StaffDashboard() {
  const { user } = useAuth();
  const [assignments, setAssignments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    staffApi.assignments()
      .then(setAssignments)
      .catch((e) => setError(e.message))
      .finally(() => setLoading(false));
  }, []);

  if (loading) return <Loader text="Loading assignments…" />;
  if (error) return <Alert>{error}</Alert>;

  const pending = assignments.filter((c) => c.status === 'ASSIGNED').length;
  const inProgress = assignments.filter((c) => c.status === 'IN_PROGRESS').length;
  const done = assignments.filter((c) => ['RESOLVED', 'CITIZEN_CONFIRMED'].includes(c.status)).length;
  const overdue = assignments.filter((c) =>
    c.slaDueAt && new Date(c.slaDueAt) < new Date() &&
    !['RESOLVED', 'CITIZEN_CONFIRMED', 'REJECTED'].includes(c.status)).length;

  return (
    <div>
      <div className="page-header">
        <div>
          <h1>Hello, {user?.name?.split(' ')[0]}</h1>
          <p className="muted">Your assigned field work at a glance.</p>
        </div>
      </div>

      <div className="stat-grid">
        <StatCard icon={<ClipboardList />} label="Total assigned" value={assignments.length} />
        <StatCard icon={<ClipboardList />} label="To start" value={pending} accent="blue" />
        <StatCard icon={<PlayCircle />} label="In progress" value={inProgress} accent="orange" />
        <StatCard icon={<CheckCircle2 />} label="Completed" value={done} accent="green" />
        <StatCard icon={<AlertTriangle />} label="Overdue" value={overdue} accent="red" />
      </div>

      <div className="card">
        <div className="card-header">
          <h3>My assignments</h3>
          <Link to="/staff/assignments" className="link">View all →</Link>
        </div>
        {assignments.length === 0 ? (
          <EmptyState title="No assignments yet" message="Complaints assigned to you will appear here." />
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr><th>Code</th><th>Category</th><th>Location</th><th>Status</th><th>Priority</th><th>SLA due</th></tr>
              </thead>
              <tbody>
                {assignments.slice(0, 8).map((c) => (
                  <tr key={c.id}>
                    <td><Link to={`/staff/assignments/${c.id}`}>{c.complaintCode}</Link></td>
                    <td>{c.category?.replace(/_/g, ' ')}</td>
                    <td>{c.location}</td>
                    <td><StatusBadge status={c.status} /></td>
                    <td><PriorityBadge priority={c.priority} /></td>
                    <td>{c.slaDueAt ? formatDate(c.slaDueAt) : '—'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}

function StatCard({ icon, label, value, accent }) {
  return (
    <div className={`stat-card ${accent ? `accent-${accent}` : ''}`}>
      <div className="stat-icon">{icon}</div>
      <div>
        <div className="stat-value">{value}</div>
        <div className="stat-label">{label}</div>
      </div>
    </div>
  );
}
