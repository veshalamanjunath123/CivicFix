/**
 * StatusBadge — colored pill for complaint statuses / priorities.
 * Statuses come from the backend enum; unknown values get a neutral style.
 */
const STATUS_COLORS = {
  SUBMITTED: 'gray',
  UNDER_REVIEW: 'blue',
  VERIFIED: 'indigo',
  ASSIGNED: 'purple',
  IN_PROGRESS: 'orange',
  RESOLVED: 'green',
  CITIZEN_CONFIRMED: 'teal',
  REJECTED: 'red',
  REOPENED: 'amber',
};

const PRIORITY_COLORS = {
  LOW: 'gray',
  MEDIUM: 'blue',
  HIGH: 'orange',
  CRITICAL: 'red',
};

export function StatusBadge({ status }) {
  const color = STATUS_COLORS[status] || 'gray';
  const label = (status || 'UNKNOWN').replace(/_/g, ' ');
  return <span className={`badge badge-${color}`}>{label}</span>;
}

export function PriorityBadge({ priority }) {
  const color = PRIORITY_COLORS[priority] || 'gray';
  return <span className={`badge badge-${color}`}>{priority || '—'}</span>;
}

export default StatusBadge;
