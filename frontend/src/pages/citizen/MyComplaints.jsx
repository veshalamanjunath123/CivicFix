import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { complaintApi } from '../../api/complaintApi';
import { StatusBadge, PriorityBadge } from '../../components/common/StatusBadge';
import Pagination from '../../components/common/Pagination';
import { Loader, Alert, EmptyState } from '../../components/common/Feedback';
import { formatDate } from '../../components/common/ComplaintDetail';
import { FilePlus2 } from 'lucide-react';

const STATUSES = ['SUBMITTED', 'UNDER_REVIEW', 'VERIFIED', 'ASSIGNED', 'IN_PROGRESS', 'RESOLVED', 'CITIZEN_CONFIRMED', 'REJECTED', 'REOPENED'];
const CATEGORIES = ['POTHOLE', 'STREETLIGHT', 'DRAINAGE', 'GARBAGE', 'WATER_LEAK', 'ELECTRICITY', 'ROAD_DAMAGE', 'PUBLIC_TOILET', 'OTHER'];
const PRIORITIES = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'];

/**
 * My complaints — paginated table with status/category/priority/date filters.
 * All filters map 1:1 to the backend ComplaintFilter query params.
 */
export default function MyComplaints() {
  const [data, setData] = useState({ content: [], totalPages: 0 });
  const [page, setPage] = useState(0);
  const [filters, setFilters] = useState({ status: '', category: '', priority: '', dateFrom: '', dateTo: '', location: '' });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = (p = page, f = filters) => {
    setLoading(true);
    setError('');
    complaintApi.myComplaints({
      page: p, size: 10,
      status: f.status, category: f.category, priority: f.priority,
      location: f.location,
      // Backend expects ISO LocalDateTime — append start/end of day for dates.
      dateFrom: f.dateFrom ? `${f.dateFrom}T00:00:00` : '',
      dateTo: f.dateTo ? `${f.dateTo}T23:59:59` : '',
    })
      .then(setData)
      .catch((e) => setError(e.message))
      .finally(() => setLoading(false));
  };

  useEffect(() => { load(0, filters); }, []); // eslint-disable-line react-hooks/exhaustive-deps

  const applyFilters = (e) => {
    e.preventDefault();
    setPage(0);
    load(0, filters);
  };

  const setFilter = (key) => (e) => setFilters({ ...filters, [key]: e.target.value });

  return (
    <div>
      <div className="page-header">
        <div>
          <h1>My complaints</h1>
          <p className="muted">{data.totalElements ?? 0} complaint(s) total</p>
        </div>
        <Link to="/citizen/new" className="btn btn-primary">
          <FilePlus2 size={16} /> New complaint
        </Link>
      </div>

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
          <input type="text" placeholder="Location contains…" value={filters.location} onChange={setFilter('location')} />
          <input type="date" value={filters.dateFrom} onChange={setFilter('dateFrom')} title="From date" />
          <input type="date" value={filters.dateTo} onChange={setFilter('dateTo')} title="To date" />
          <button className="btn btn-primary" type="submit">Filter</button>
        </form>
      </div>

      <div className="card">
        {loading ? <Loader /> : error ? <Alert>{error}</Alert> : (
          <>
            {data.content.length === 0 ? (
              <EmptyState title="No complaints found" message="Try adjusting your filters." />
            ) : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Code</th><th>Category</th><th>Location</th>
                      <th>Status</th><th>Priority</th><th>Submitted</th><th>SLA due</th>
                    </tr>
                  </thead>
                  <tbody>
                    {data.content.map((c) => (
                      <tr key={c.id}>
                        <td><Link to={`/citizen/complaints/${c.id}`}>{c.complaintCode}</Link></td>
                        <td>{c.category?.replace(/_/g, ' ')}</td>
                        <td>{c.location}</td>
                        <td><StatusBadge status={c.status} /></td>
                        <td><PriorityBadge priority={c.priority} /></td>
                        <td>{formatDate(c.createdAt)}</td>
                        <td>{c.slaDueAt ? formatDate(c.slaDueAt) : '—'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
            <Pagination page={data.page} totalPages={data.totalPages}
                        onPage={(p) => { setPage(p); load(p, filters); }} />
          </>
        )}
      </div>
    </div>
  );
}
