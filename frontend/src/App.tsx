import type { ReactNode } from 'react';
import { Navigate, Route, Routes } from 'react-router-dom';
import type { Role } from './api/types';
import { useAuth } from './auth/AuthContext';
import { RequireAuth } from './auth/RequireAuth';
import { homePathForRole } from './auth/roles';
import { AppLayout } from './layouts/AppLayout';
import { AuditLogPage } from './pages/admin/AuditLogPage';
import { CatalogPage } from './pages/admin/CatalogPage';
import { ClassDetailPage } from './pages/admin/ClassDetailPage';
import { ClassesPage } from './pages/admin/ClassesPage';
import { StudentDetailPage } from './pages/admin/StudentDetailPage';
import { StudentsPage } from './pages/admin/StudentsPage';
import { TeachersPage } from './pages/admin/TeachersPage';
import { TimetablePage } from './pages/admin/TimetablePage';
import { FamilyHomePage } from './pages/family/FamilyHomePage';
import { ClassStudentsPage } from './pages/teacher/ClassStudentsPage';
import { MyClassesPage } from './pages/teacher/MyClassesPage';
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
        <Route path="/admin/catalog" element={only(['ADMIN'], <CatalogPage />)} />
        <Route path="/admin/teachers" element={only(['ADMIN'], <TeachersPage />)} />
        <Route path="/admin/students" element={only(['ADMIN'], <StudentsPage />)} />
        <Route path="/admin/students/:studentId" element={only(['ADMIN'], <StudentDetailPage />)} />
        <Route path="/admin/classes" element={only(['ADMIN'], <ClassesPage />)} />
        <Route path="/admin/classes/:classId" element={only(['ADMIN'], <ClassDetailPage />)} />
        <Route path="/admin/timetable" element={only(['ADMIN'], <TimetablePage />)} />
        <Route path="/teacher" element={only(['TEACHER'], <MyClassesPage />)} />
        <Route path="/teacher/classes/:classId" element={only(['TEACHER'], <ClassStudentsPage />)} />
        <Route path="/family" element={only(['FAMILY'], <FamilyHomePage />)} />
      </Route>
      <Route path="*" element={<RootRedirect />} />
    </Routes>
  );
}
