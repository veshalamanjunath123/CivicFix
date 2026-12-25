import api from './axiosConfig';

/**
 * Staff API — /api/staff/** requires ROLE_STAFF.
 * {complaintId} must be a complaint actually assigned to the logged-in staff
 * member; the backend verifies the assignment row before acting.
 */
export const staffApi = {
  // GET /api/staff/assignments -> ComplaintResponse[] (no pagination)
  assignments: () => api.get('/api/staff/assignments').then((r) => r.data),

  assignmentDetail: (complaintId) =>
    api.get(`/api/staff/assignments/${complaintId}`).then((r) => r.data),

  // POST /api/staff/assignments/{id}/start — multipart, "proof" photo required.
  startWork: (complaintId, proofFile) => {
    const formData = new FormData();
    formData.append('proof', proofFile);
    return api.post(`/api/staff/assignments/${complaintId}/start`, formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    }).then((r) => r.data);
  },

  // POST /api/staff/assignments/{id}/complete — proof photo + remarks required.
  completeWork: (complaintId, proofFile, remarks) => {
    const formData = new FormData();
    formData.append('proof', proofFile);
    formData.append('remarks', remarks);
    return api.post(`/api/staff/assignments/${complaintId}/complete`, formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    }).then((r) => r.data);
  },
};
