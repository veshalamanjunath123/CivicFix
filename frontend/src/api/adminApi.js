import api from './axiosConfig';

/**
 * Admin API — every endpoint under /api/admin/** requires ROLE_ADMIN.
 * Department shape: { id, name, description, isActive, createdAt }
 * UserResponse shape: { id, name, email, phone, role, departmentId, isActive }
 * StaffWorkload shape: { staffId, staffName, email, departmentName,
 *                        totalAssigned, inProgress, resolved, confirmed }
 * DashboardStats shape: { totalComplaints, byStatus{}, byCategory{},
 *                         byDepartment{}, overdueCount, resolvedCount,
 *                         avgResolutionHours }
 */

function toParams(filters = {}) {
  const params = new URLSearchParams();
  Object.entries(filters).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') {
      params.append(key, value);
    }
  });
  return params.toString();
}

export const adminApi = {
  // ---- Complaints ----
  complaints: (filters = {}) =>
    api.get(`/api/admin/complaints?${toParams(filters)}`).then((r) => r.data),
  overdue: () => api.get('/api/admin/complaints/overdue').then((r) => r.data),
  review: (id) => api.post(`/api/admin/complaints/${id}/review`).then((r) => r.data),
  verify: (id) => api.post(`/api/admin/complaints/${id}/verify`).then((r) => r.data),
  reject: (id, reason) =>
    api.post(`/api/admin/complaints/${id}/reject`, { reason }).then((r) => r.data),
  assign: (id, payload) =>
    api.post(`/api/admin/complaints/${id}/assign`, payload).then((r) => r.data),
  updatePriority: (id, priority) =>
    api.patch(`/api/admin/complaints/${id}/priority`, { priority }).then((r) => r.data),
  dashboardStats: () => api.get('/api/admin/dashboard/stats').then((r) => r.data),

  // ---- Departments ----
  departments: () => api.get('/api/admin/departments').then((r) => r.data),
  department: (id) => api.get(`/api/admin/departments/${id}`).then((r) => r.data),
  createDepartment: (data) => api.post('/api/admin/departments', data).then((r) => r.data),
  updateDepartment: (id, data) => api.put(`/api/admin/departments/${id}`, data).then((r) => r.data),
  setDepartmentActive: (id, active) =>
    api.patch(`/api/admin/departments/${id}/active`, { active }).then((r) => r.data),

  // ---- Staff ----
  staff: () => api.get('/api/admin/staff').then((r) => r.data),
  staffMember: (id) => api.get(`/api/admin/staff/${id}`).then((r) => r.data),
  createStaff: (data) => api.post('/api/admin/staff', data).then((r) => r.data),
  updateStaff: (id, data) => api.put(`/api/admin/staff/${id}`, data).then((r) => r.data),
  setStaffActive: (id, active) =>
    api.patch(`/api/admin/staff/${id}/active`, { active }).then((r) => r.data),
  staffWorkload: () => api.get('/api/admin/staff/workload').then((r) => r.data),

  // ---- Citizens ----
  citizens: () => api.get('/api/admin/citizens').then((r) => r.data),
  citizen: (id) => api.get(`/api/admin/citizens/${id}`).then((r) => r.data),
  setCitizenActive: (id, active) =>
    api.patch(`/api/admin/citizens/${id}/active`, { active }).then((r) => r.data),
};
