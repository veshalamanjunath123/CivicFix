import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { AuthProvider, useAuth } from './context/AuthContext';
import Layout from './components/layout/Layout';
import { ProtectedRoute, RoleRoute } from './components/protected/ProtectedRoute';

import Login from './pages/auth/Login';
import Register from './pages/auth/Register';
import CitizenDashboard from './pages/citizen/CitizenDashboard';
import CreateComplaint from './pages/citizen/CreateComplaint';
import MyComplaints from './pages/citizen/MyComplaints';
import CitizenComplaintDetails from './pages/citizen/ComplaintDetails';
import StaffDashboard from './pages/staff/StaffDashboard';
import AssignedComplaints from './pages/staff/AssignedComplaints';
import StaffComplaintDetails from './pages/staff/StaffComplaintDetails';
import AdminDashboard from './pages/admin/AdminDashboard';
import ManageComplaints from './pages/admin/ManageComplaints';
import AdminComplaintDetails from './pages/admin/ComplaintDetails';
import ManageDepartments from './pages/admin/ManageDepartments';
import ManageStaff from './pages/admin/ManageStaff';
import ManageCitizens from './pages/admin/ManageCitizens';
import Unauthorized from './pages/common/Unauthorized';
import NotFound from './pages/common/NotFound';

/** Sends logged-in users to their role home; everyone else to /login. */
function HomeRedirect() {
  const { user } = useAuth();
  if (!user) return <Navigate to="/login" replace />;
  return <Navigate to={{ CITIZEN: '/citizen', STAFF: '/staff', ADMIN: '/admin' }[user.role] || '/login'} replace />;
}

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Routes>
          {/* Public pages */}
          <Route path="/login" element={<Login />} />
          <Route path="/register" element={<Register />} />
          <Route path="/" element={<HomeRedirect />} />

          {/* Any authenticated user */}
          <Route element={<ProtectedRoute />}>
            <Route element={<Layout />}>
              {/* Citizen routes */}
              <Route element={<RoleRoute roles={['CITIZEN']} />}>
                <Route path="/citizen" element={<CitizenDashboard />} />
                <Route path="/citizen/new" element={<CreateComplaint />} />
                <Route path="/citizen/complaints" element={<MyComplaints />} />
                <Route path="/citizen/complaints/:id" element={<CitizenComplaintDetails />} />
              </Route>

              {/* Staff routes */}
              <Route element={<RoleRoute roles={['STAFF']} />}>
                <Route path="/staff" element={<StaffDashboard />} />
                <Route path="/staff/assignments" element={<AssignedComplaints />} />
                <Route path="/staff/assignments/:complaintId" element={<StaffComplaintDetails />} />
              </Route>

              {/* Admin routes */}
              <Route element={<RoleRoute roles={['ADMIN']} />}>
                <Route path="/admin" element={<AdminDashboard />} />
                <Route path="/admin/complaints" element={<ManageComplaints />} />
                <Route path="/admin/complaints/:id" element={<AdminComplaintDetails />} />
                <Route path="/admin/departments" element={<ManageDepartments />} />
                <Route path="/admin/staff" element={<ManageStaff />} />
                <Route path="/admin/citizens" element={<ManageCitizens />} />
              </Route>
            </Route>
          </Route>

          <Route path="/unauthorized" element={<Unauthorized />} />
          <Route path="*" element={<NotFound />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}
