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
import { AbsencesPage } from './pages/admin/AbsencesPage';
import { DebtsPage } from './pages/admin/DebtsPage';
import { InvoiceDetailPage } from './pages/admin/InvoiceDetailPage';
import { InvoicesPage } from './pages/admin/InvoicesPage';
import { ReceiptPage } from './pages/admin/ReceiptPage';
import { FamilyFeesPage } from './pages/family/FamilyFeesPage';
import { FamilyHomeworkPage } from './pages/family/FamilyHomeworkPage';
import { FamilyLearningPage } from './pages/family/FamilyLearningPage';
import { HomeworkDetailView } from './pages/learning/HomeworkDetailView';
import { TestDetailView } from './pages/learning/TestDetailView';
import { ReportsPage } from './pages/admin/ReportsPage';
import { SessionDetailPage } from './pages/admin/SessionDetailPage';
import { SessionsPage } from './pages/admin/SessionsPage';
import { FamilyAttendancePage } from './pages/family/FamilyAttendancePage';
import { FamilySchedulePage } from './pages/family/FamilySchedulePage';
import { TeacherSchedulePage } from './pages/teacher/TeacherSchedulePage';
import { TeacherSessionPage } from './pages/teacher/TeacherSessionPage';
import { NotificationsPage } from './pages/NotificationsPage';
import { MessagesPage } from './pages/MessagesPage';
import { AnnouncementsPage } from './pages/AnnouncementsPage';
import { SettingsPage } from './pages/admin/SettingsPage';
import { BackupsPage } from './pages/admin/BackupsPage';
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
        <Route path="/notifications" element={<NotificationsPage />} />
        <Route path="/messages" element={<MessagesPage />} />
        <Route path="/admin/announcements" element={only(['ADMIN'], <AnnouncementsPage mode="admin" />)} />
        <Route path="/teacher/announcements" element={only(['TEACHER'], <AnnouncementsPage mode="teacher" />)} />
        <Route path="/admin/settings" element={only(['ADMIN'], <SettingsPage />)} />
        <Route path="/admin/backups" element={only(['ADMIN'], <BackupsPage />)} />
        <Route path="/admin/sessions" element={only(['ADMIN'], <SessionsPage />)} />
        <Route path="/admin/sessions/:sessionId" element={only(['ADMIN'], <SessionDetailPage />)} />
        <Route path="/admin/absences" element={only(['ADMIN'], <AbsencesPage />)} />
        <Route path="/admin/reports" element={only(['ADMIN'], <ReportsPage />)} />
        <Route path="/admin/invoices" element={only(['ADMIN'], <InvoicesPage />)} />
        <Route path="/admin/invoices/:invoiceId" element={only(['ADMIN'], <InvoiceDetailPage />)} />
        <Route path="/admin/receipts/:paymentId" element={only(['ADMIN'], <ReceiptPage />)} />
        <Route path="/admin/debts" element={only(['ADMIN'], <DebtsPage />)} />
        <Route path="/family/fees" element={only(['FAMILY'], <FamilyFeesPage />)} />
        <Route path="/family/learning" element={only(['FAMILY'], <FamilyLearningPage />)} />
        <Route path="/family/homework" element={only(['FAMILY'], <FamilyHomeworkPage />)} />
        <Route path="/teacher/homework/:homeworkId" element={only(['TEACHER'], <HomeworkDetailView mode="teacher" />)} />
        <Route path="/teacher/tests/:testId" element={only(['TEACHER'], <TestDetailView mode="teacher" />)} />
        <Route path="/admin/homework/:homeworkId" element={only(['ADMIN'], <HomeworkDetailView mode="admin" />)} />
        <Route path="/admin/tests/:testId" element={only(['ADMIN'], <TestDetailView mode="admin" />)} />
        <Route path="/teacher" element={only(['TEACHER'], <TeacherSchedulePage />)} />
        <Route path="/teacher/sessions/:sessionId" element={only(['TEACHER'], <TeacherSessionPage />)} />
        <Route path="/teacher/classes" element={only(['TEACHER'], <MyClassesPage />)} />
        <Route path="/teacher/classes/:classId" element={only(['TEACHER'], <ClassStudentsPage />)} />
        <Route path="/family" element={only(['FAMILY'], <FamilyHomePage />)} />
        <Route path="/family/schedule" element={only(['FAMILY'], <FamilySchedulePage />)} />
        <Route path="/family/attendance" element={only(['FAMILY'], <FamilyAttendancePage />)} />
      </Route>
      <Route path="*" element={<RootRedirect />} />
    </Routes>
  );
}
