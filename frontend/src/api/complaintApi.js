import api from './axiosConfig';

/**
 * Complaint API — citizen endpoints plus the shared detail/history/comments
 * endpoints used by all roles.
 *
 * ComplaintResponse shape:
 * { id, complaintCode, citizenId, citizenName, category, description,
 *   location, priority, status, departmentId, departmentName, slaDueAt,
 *   resolutionRemarks, createdAt, updatedAt, attachments[] }
 *
 * PageResponse shape: { content[], page, size, totalElements, totalPages }
 */

// Build a query string from a filters object, skipping empty values.
function toParams(filters = {}) {
  const params = new URLSearchParams();
  Object.entries(filters).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') {
      params.append(key, value);
    }
  });
  return params.toString();
}

export const complaintApi = {
  // POST /api/complaints — multipart form (category, description, location,
  // latitude?, longitude?, image?).
  create: (formData) =>
    api.post('/api/complaints', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    }).then((r) => r.data),

  // GET /api/complaints/my — paginated + filterable (ComplaintFilter fields).
  myComplaints: (filters = {}) =>
    api.get(`/api/complaints/my?${toParams(filters)}`).then((r) => r.data),

  // GET /api/complaints/my/stats -> { SUBMITTED: n, ..., TOTAL: n }
  myStats: () => api.get('/api/complaints/my/stats').then((r) => r.data),

  // Shared detail endpoints (authorized per role on the backend).
  getById: (id) => api.get(`/api/complaints/${id}`).then((r) => r.data),
  history: (id) => api.get(`/api/complaints/${id}/history`).then((r) => r.data),
  comments: (id) => api.get(`/api/complaints/${id}/comments`).then((r) => r.data),
  addComment: (id, message) =>
    api.post(`/api/complaints/${id}/comments`, { message }).then((r) => r.data),
  confirm: (id) => api.post(`/api/complaints/${id}/confirm`).then((r) => r.data),
  reopen: (id, reason) =>
    api.post(`/api/complaints/${id}/reopen`, { reason }).then((r) => r.data),
};
