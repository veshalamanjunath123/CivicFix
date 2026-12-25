import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { adminApi } from '../../api/adminApi';
import { StatusBadge, PriorityBadge } from '../../components/common/StatusBadge';
import Pagination from '../../components/common/Pagination';
import { Loader, Alert, EmptyState } from '../../components/common/Feedback';
import { formatDate } from '../../components/common/ComplaintDetail';

const STATUSES = ['SUBMITTED', 'UNDER_REVIEW', 'VERIFIED', 'ASSIGNED', 'IN_PROGRESS', 'RESOLVED', 'CITIZEN_CONFIRMED', 'REJECTED', 'REOPENED'];
const CATEGORIES = ['POTHOLE', 'STREETLIGHT', 'DRAINAGE', 'GARBAGE', 'WATER_LEAK', 'ELECTRICITY', 'ROAD_DAMAGE', 'PUBLIC_TOILET', 'OTHER'];
const PRIORITIES = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'];

/** All complaints across the city — filters + pagination via ComplaintFilter. */
export default function ManageComplaints() {
  const [data, setData] = useState({ content: [], totalPages: 0, totalElements: 0 });
  const [page, setPage] = useState(0);
  const [filters, setFilters] = useState({ status: '', category: '', priority: '', location: '', departmentId: '' });
  const [departments, setDepartments] = useState([]);
  const [overdue, setOverdue] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    adminApi.departments().then(setDepartments).catch(() => {});
    // Overdue list: assigned complaints past their SLA deadline.
    adminApi.overdue().then(setOverdue).catch(() => {});
    load(0, filters);
  }, []); // eslint-disable-line react-hooks/exhaustive-deps

  const load = (p = page, f = filters) => {
    setLoading(true);
    setError('');
    adminApi.complaints({
      page: p, size: 10,
      status: f.status, category: f.category, priority: f.priority,
      location: f.location, departmentId: f.departmentId,
    })
      .then(setData)
      .catch((e) => setError(e.message))
      .finally(() => setLoading(false));
  };

  const applyFilters = (e) => { e.preventDefault(); setPage(0); load(0, filters); };
  const setFilter = (key) => (e) => setFilters({ ...filters, [key]: e.target.value });

  return (
    <div>
      <div className="page-header">
        <div>
          <h1>All complaints</h1>
          <p className="muted">{data.totalElements ?? 0} complaint(s)</p>
        </div>
      </div>

      {overdue.length > 0 && (
        <div className="card overdue-card">
          <div className="card-header">
            <h3><span className="badge badge-red">{overdue.length} OVERDUE</span> Past SLA deadline</h3>
          </div>
          <div className="table-wrap">
            <table>
              <thead><tr><th>Code</th><th>Category</th><th>Department</th><th>Citizen</th><th>SLA due</th></tr></thead>
              <tbody>
                {overdue.slice(0, 5).map((c) => (
                  <tr key={c.id}>
                    <td><Link to={`/admin/complaints/${c.id}`}>{c.complaintCode}</Link></td>
                    <td>{c.category?.replace(/_/g, ' ')}</td>
                    <td>{c.departmentName || '—'}</td>
                    <td>{c.citizenName || '—'}</td>
                    <td className="text-danger">{formatDate(c.slaDueAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      <div className="card filter-bar">
        <form onSubmit={applyFilters} className="filter-form">
          <select value={filters.status} onChange={setFilter('status')}>
            <option value="">All statuses</option>
            {STATUSES.map((s) => <option key={s} value={s}>{s.replace(/_/g, ' ')}</option>)}
          </select>
          <select value={filters.category} onChange={setFilter('category')}>
            <option value="">All categories</option>
            {CATEGORIES.map((c) => <option key={c} value={c}>{c.replace(/_/g, ' ')}</option>)}
          </select>
          <select value={filters.priority} onChange={setFilter('priority')}>
            <option value="">All priorities</option>
            {PRIORITIES.map((p) => <option key={p} value={p}>{p}</option>)}
          </select>
          <select value={filters.departmentId} onChange={setFilter('departmentId')}>
            <option value="">All departments</option>
            {departments.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
          </select>
          <input type="text" placeholder="Location contains…" value={filters.location} onChange={setFilter('location')} />
          <button className="btn btn-primary" type="submit">Filter</button>
        </form>
      </div>

      <div className="card">
        {loading ? <Loader /> : error ? <Alert>{error}</Alert> : data.content.length === 0 ? (
          <EmptyState title="No complaints found" />
        ) : (
          <>
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>Code</th><th>Citizen</th><th>Category</th><th>Location</th>
                    <th>Status</th><th>Priority</th><th>Department</th><th>Submitted</th>
                  </tr>
                </thead>
                <tbody>
                  {data.content.map((c) => (
                    <tr key={c.id}>
                      <td><Link to={`/admin/complaints/${c.id}`}>{c.complaintCode}</Link></td>
                      <td>{c.citizenName || '—'}</td>
                      <td>{c.category?.replace(/_/g, ' ')}</td>
                      <td>{c.location}</td>
                      <td><StatusBadge status={c.status} /></td>
                      <td><PriorityBadge priority={c.priority} /></td>
                      <td>{c.departmentName || '—'}</td>
                      <td>{formatDate(c.createdAt)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <Pagination page={data.page} totalPages={data.totalPages}
                        onPage={(p) => { setPage(p); load(p, filters); }} />
          </>
        )}
      </div>
    </div>
  );
}
