import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { complaintApi } from '../../api/complaintApi';
import { useAuth } from '../../context/AuthContext';
import { StatusBadge, PriorityBadge } from '../../components/common/StatusBadge';
import { Loader, Alert, EmptyState } from '../../components/common/Feedback';
import { formatDate } from '../../components/common/ComplaintDetail';
import { FilePlus2, ClipboardList, CheckCircle2, XCircle, Clock } from 'lucide-react';

/**
 * Citizen dashboard — every number comes from GET /api/complaints/my/stats
 * and the recent list from GET /api/complaints/my?size=5. Nothing is faked.
 */
export default function CitizenDashboard() {
  const { user } = useAuth();
  const [stats, setStats] = useState(null);
  const [recent, setRecent] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    Promise.all([
      complaintApi.myStats(),
      complaintApi.myComplaints({ page: 0, size: 5 }),
    ])
      .then(([s, page]) => {
        setStats(s);
        setRecent(page.content || []);
      })
      .catch((e) => setError(e.message))
      .finally(() => setLoading(false));
  }, []);

  if (loading) return <Loader text="Loading dashboard…" />;
  if (error) return <Alert>{error}</Alert>;

  const total = stats?.TOTAL || 0;
  const pending = (stats?.SUBMITTED || 0) + (stats?.UNDER_REVIEW || 0) + (stats?.VERIFIED || 0) + (stats?.ASSIGNED || 0);
  const inProgress = stats?.IN_PROGRESS || 0;
  const resolved = (stats?.RESOLVED || 0) + (stats?.CITIZEN_CONFIRMED || 0);
  const rejected = stats?.REJECTED || 0;

  return (
    <div>
      <div className="page-header">
        <div>
          <h1>Welcome, {user?.name?.split(' ')[0]}</h1>
          <p className="muted">Report civic issues and track their resolution.</p>
        </div>
        <Link to="/citizen/new" className="btn btn-primary">
          <FilePlus2 size={16} /> Report an Issue
        </Link>
      </div>

      <div className="stat-grid">
        <StatCard icon={<ClipboardList />} label="Total complaints" value={total} />
        <StatCard icon={<Clock />} label="Pending / in queue" value={pending} />
        <StatCard icon={<Clock />} label="In progress" value={inProgress} accent="orange" />
        <StatCard icon={<CheckCircle2 />} label="Resolved" value={resolved} accent="green" />
        <StatCard icon={<XCircle />} label="Rejected" value={rejected} accent="red" />
      </div>

      <div className="card">
        <div className="card-header">
          <h3>Recent complaints</h3>
          <Link to="/citizen/complaints" className="link">View all →</Link>
        </div>
        {recent.length === 0 ? (
          <EmptyState
            title="No complaints yet"
            message="When you report a civic issue it will appear here."
          />
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Code</th><th>Category</th><th>Location</th>
                  <th>Status</th><th>Priority</th><th>Submitted</th>
                </tr>
              </thead>
              <tbody>
                {recent.map((c) => (
                  <tr key={c.id} onClick={() => {}} className="row-click"
                      // navigate handled by wrapping link below
                  >
                    <td>
                      <Link to={`/citizen/complaints/${c.id}`}>{c.complaintCode}</Link>
                    </td>
                    <td>{c.category}</td>
                    <td>{c.location}</td>
                    <td><StatusBadge status={c.status} /></td>
                    <td><PriorityBadge priority={c.priority} /></td>
                    <td>{formatDate(c.createdAt)}</td>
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
