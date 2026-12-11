import type { ReactNode } from 'react';
import { Navigate, Route, Routes } from 'react-router-dom';
import type { Role } from './api/types';
import { useAuth } from './auth/AuthContext';
import { RequireAuth } from './auth/RequireAuth';
import { homePathForRole } from './auth/roles';
import { AppLayout } from './layouts/AppLayout';
import { AuditLogPage } from './pages/admin/AuditLogPage';
import { UsersPage } from './pages/admin/UsersPage';
import { ChangePasswordPage } from './pages/ChangePasswordPage';
import { HomePlaceholder } from './pages/HomePlaceholder';
import { LoginPage } from './pages/LoginPage';
import { ProfilePage } from './pages/ProfilePage';

function RootRedirect() {
  const { user } = useAuth();
  if (user === undefined) return null;
  return <Navigate to={user ? homePathForRole(user.role) : '/login'} replace />;
}

const only = (roles: Role[], page: ReactNode) => <RequireAuth roles={roles}>{page}</RequireAuth>;

export function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route
        element={
          <RequireAuth>
            <AppLayout />
          </RequireAuth>
        }
      >
        <Route path="/change-password" element={<ChangePasswordPage />} />
        <Route path="/profile" element={<ProfilePage />} />
        <Route path="/admin" element={only(['ADMIN'], <HomePlaceholder title="Tổng quan" />)} />
        <Route path="/admin/users" element={only(['ADMIN'], <UsersPage />)} />
        <Route path="/admin/audit-logs" element={only(['ADMIN'], <AuditLogPage />)} />
        <Route path="/teacher" element={only(['TEACHER'], <HomePlaceholder title="Trang chủ giáo viên" />)} />
        <Route path="/family" element={only(['FAMILY'], <HomePlaceholder title="Trang chủ gia đình" />)} />
      </Route>
      <Route path="*" element={<RootRedirect />} />
    </Routes>
  );
}
