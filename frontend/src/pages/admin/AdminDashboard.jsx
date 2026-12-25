import { useEffect, useState } from 'react';
import { adminApi } from '../../api/adminApi';
import { Loader, Alert } from '../../components/common/Feedback';
import {
  ClipboardList, Clock, AlertTriangle, CheckCircle2, XCircle,
  Timer, Building2, Users,
} from 'lucide-react';

/**
 * Admin dashboard — every figure is a real SQL aggregate from
 * GET /api/admin/dashboard/stats and GET /api/admin/staff/workload.
 */
export default function AdminDashboard() {
  const [stats, setStats] = useState(null);
  const [workload, setWorkload] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    Promise.all([adminApi.dashboardStats(), adminApi.staffWorkload()])
      .then(([s, w]) => { setStats(s); setWorkload(w); })
      .catch((e) => setError(e.message))
      .finally(() => setLoading(false));
  }, []);

  if (loading) return <Loader text="Loading dashboard…" />;
  if (error) return <Alert>{error}</Alert>;
  if (!stats) return null;

  const byStatus = stats.byStatus || {};
  const byCategory = stats.byCategory || {};
  const byDepartment = stats.byDepartment || {};
  const resolved = stats.resolvedCount ?? 0;

  return (
    <div>
      <div className="page-header">
        <div>
          <h1>Admin dashboard</h1>
          <p className="muted">City-wide complaint overview</p>
        </div>
      </div>

      <div className="stat-grid">
        <StatCard icon={<ClipboardList />} label="Total complaints" value={stats.totalComplaints} />
        <StatCard icon={<Clock />} label="Pending" value={(byStatus.SUBMITTED || 0) + (byStatus.UNDER_REVIEW || 0) + (byStatus.VERIFIED || 0)} />
        <StatCard icon={<ClipboardList />} label="In progress" value={(byStatus.ASSIGNED || 0) + (byStatus.IN_PROGRESS || 0)} accent="orange" />
        <StatCard icon={<CheckCircle2 />} label="Resolved" value={resolved} accent="green" />
        <StatCard icon={<XCircle />} label="Rejected" value={byStatus.REJECTED || 0} accent="red" />
        <StatCard icon={<AlertTriangle />} label="Overdue" value={stats.overdueCount} accent="red" />
        <StatCard icon={<Timer />} label="Avg resolution"
                  value={stats.avgResolutionHours != null ? `${stats.avgResolutionHours.toFixed(1)}h` : '—'} />
      </div>

      <div className="dashboard-cols">
        <div className="card">
          <h3>Complaints by status</h3>
          <BarList data={byStatus} />
        </div>
        <div className="card">
          <h3>Complaints by category</h3>
          <BarList data={byCategory} />
        </div>
        <div className="card">
          <h3>Complaints by department</h3>
          <BarList data={byDepartment} />
        </div>
        <div className="card">
          <h3>Staff workload</h3>
          {workload.length === 0 ? (
            <p className="muted">No staff members yet.</p>
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr><th>Staff</th><th>Department</th><th>Assigned</th><th>In progress</th><th>Resolved</th></tr>
                </thead>
                <tbody>
                  {workload.map((w) => (
                    <tr key={w.staffId}>
                      <td>{w.staffName}<div className="muted small">{w.email}</div></td>
                      <td>{w.departmentName || '—'}</td>
                      <td>{w.totalAssigned}</td>
                      <td>{w.inProgress}</td>
                      <td>{w.resolved}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}

/** Simple horizontal bar list — no chart library needed for counts. */
function BarList({ data }) {
  const entries = Object.entries(data).sort((a, b) => b[1] - a[1]);
  const max = Math.max(1, ...entries.map(([, v]) => v));
  if (entries.length === 0) return <p className="muted">No data yet.</p>;
  return (
    <ul className="bar-list">
      {entries.map(([key, value]) => (
        <li key={key}>
          <span className="bar-label">{key.replace(/_/g, ' ')}</span>
          <div className="bar-track">
            <div className="bar-fill" style={{ width: `${(value / max) * 100}%` }} />
          </div>
          <span className="bar-value">{value}</span>
        </li>
      ))}
    </ul>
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
