import { useRef, useState, type ReactNode } from 'react';
import { Navigate, Route, Routes, matchPath, useLocation, useNavigate, type Location } from 'react-router-dom';
import { DetailClosedContext, DetailModal } from './components/DetailModal';
import { RegistrationsPage } from './pages/RegistrationsPage';
import type { Role } from './api/types';
import { useAuth } from './auth/AuthContext';
import { RequireAuth } from './auth/RequireAuth';
import { homePathForRole } from './auth/roles';
import { AppLayout, type Page } from './layouts/AppLayout';
import { AuditLogPage } from './pages/admin/AuditLogPage';
import { QueryLogsPage } from './pages/admin/QueryLogsPage';
import { CatalogPage } from './pages/admin/CatalogPage';
import { DashboardPage } from './pages/admin/DashboardPage';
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
import { LoginPage } from './pages/LoginPage';
import { ProfilePage } from './pages/ProfilePage';

function RootRedirect() {
  const { user } = useAuth();
  if (user === undefined) return null;
  return <Navigate to={user ? homePathForRole(user.role) : '/login'} replace />;
}

const only = (roles: Role[] | undefined, page: ReactNode) => <RequireAuth roles={roles}>{page}</RequireAuth>;

/**
 * Detail screens. Opened from another screen of the app, they show in a wide popup over that screen, which stays
 * as it was (filters, page) and comes back when the popup closes. Opened directly (a pasted link, a reload) they
 * show as a full page. The receipt stays a full page so it prints cleanly.
 */
const DETAIL_ROUTES: Page[] = [
  { path: '/admin/students/:studentId', title: 'Chi tiết học sinh', roles: ['ADMIN'], element: <StudentDetailPage /> },
  { path: '/admin/classes/:classId', title: 'Chi tiết lớp', roles: ['ADMIN'], element: <ClassDetailPage /> },
  { path: '/admin/sessions/:sessionId', title: 'Chi tiết buổi học', roles: ['ADMIN'], element: <SessionDetailPage /> },
  { path: '/admin/invoices/:invoiceId', title: 'Chi tiết phiếu thu', roles: ['ADMIN'], element: <InvoiceDetailPage /> },
  { path: '/teacher/homework/:homeworkId', title: 'Chi tiết bài tập', roles: ['TEACHER'], element: <HomeworkDetailView mode="teacher" /> },
  { path: '/teacher/tests/:testId', title: 'Chi tiết bài kiểm tra', roles: ['TEACHER'], element: <TestDetailView mode="teacher" /> },
  { path: '/admin/homework/:homeworkId', title: 'Chi tiết bài tập', roles: ['ADMIN'], element: <HomeworkDetailView mode="admin" /> },
  { path: '/admin/tests/:testId', title: 'Chi tiết bài kiểm tra', roles: ['ADMIN'], element: <TestDetailView mode="admin" /> },
  { path: '/teacher/sessions/:sessionId', title: 'Chi tiết buổi học', roles: ['TEACHER'], element: <TeacherSessionPage /> },
  { path: '/teacher/classes/:classId', title: 'Chi tiết lớp', roles: ['TEACHER'], element: <ClassStudentsPage /> },
];

/** Every screen. Each one opens as a tab named after its menu entry, or its title here (see AppLayout). */
const PAGES: Page[] = [
  { path: '/change-password', element: <ChangePasswordPage /> },
  { path: '/profile', element: <ProfilePage /> },
  { path: '/admin', roles: ['ADMIN'], element: <DashboardPage /> },
  { path: '/admin/users', roles: ['ADMIN'], element: <UsersPage /> },
  { path: '/admin/audit-logs', roles: ['ADMIN'], element: <AuditLogPage /> },
  { path: '/admin/query-logs', roles: ['ADMIN'], element: <QueryLogsPage /> },
  { path: '/admin/catalog', roles: ['ADMIN'], element: <CatalogPage /> },
  { path: '/admin/teachers', roles: ['ADMIN'], element: <TeachersPage /> },
  { path: '/admin/students', roles: ['ADMIN'], element: <StudentsPage /> },
  { path: '/admin/classes', roles: ['ADMIN'], element: <ClassesPage /> },
  { path: '/admin/timetable', roles: ['ADMIN'], element: <TimetablePage /> },
  { path: '/admin/registrations', roles: ['ADMIN'], element: <RegistrationsPage mode="admin" /> },
  { path: '/teacher/registrations', roles: ['TEACHER'], element: <RegistrationsPage mode="teacher" /> },
  { path: '/notifications', element: <NotificationsPage /> },
  { path: '/messages', element: <MessagesPage /> },
  { path: '/admin/announcements', roles: ['ADMIN'], element: <AnnouncementsPage mode="admin" /> },
  { path: '/teacher/announcements', roles: ['TEACHER'], element: <AnnouncementsPage mode="teacher" /> },
  { path: '/admin/settings', roles: ['ADMIN'], element: <SettingsPage /> },
  { path: '/admin/backups', roles: ['ADMIN'], element: <BackupsPage /> },
  { path: '/admin/sessions', roles: ['ADMIN'], element: <SessionsPage /> },
  { path: '/admin/absences', roles: ['ADMIN'], element: <AbsencesPage /> },
  { path: '/admin/reports', roles: ['ADMIN'], element: <ReportsPage /> },
  { path: '/admin/invoices', roles: ['ADMIN'], element: <InvoicesPage /> },
  { path: '/admin/receipts/:paymentId', title: 'Biên lai', roles: ['ADMIN'], element: <ReceiptPage /> },
  { path: '/admin/debts', roles: ['ADMIN'], element: <DebtsPage /> },
  { path: '/family/fees', roles: ['FAMILY'], element: <FamilyFeesPage /> },
  { path: '/family/learning', roles: ['FAMILY'], element: <FamilyLearningPage /> },
  { path: '/family/homework', roles: ['FAMILY'], element: <FamilyHomeworkPage /> },
  { path: '/teacher', roles: ['TEACHER'], element: <TeacherSchedulePage /> },
  { path: '/teacher/classes', roles: ['TEACHER'], element: <MyClassesPage /> },
  { path: '/family', roles: ['FAMILY'], element: <FamilyHomePage /> },
  { path: '/family/schedule', roles: ['FAMILY'], element: <FamilySchedulePage /> },
  { path: '/family/attendance', roles: ['FAMILY'], element: <FamilyAttendancePage /> },
  ...DETAIL_ROUTES,
];

const isDetail = (pathname: string) => DETAIL_ROUTES.some((r) => matchPath(r.path, pathname));

export function App() {
  const location = useLocation();
  const navigate = useNavigate();
  // The last non-detail screen; a detail opened from it shows in a popup over it.
  const lastPage = useRef<Location | null>(null);
  // A detail opened on its own (a pasted link) is a tab; going back to that tab must not turn it into a popup.
  const detail = isDetail(location.pathname) && !location.state?.asPage;
  if (!detail) lastPage.current = location;
  const background = detail ? lastPage.current : null;
  const [closed, setClosed] = useState(0);
  const closeDetail = (to: Location) => {
    setClosed((n) => n + 1);
    navigate(to, { state: to.state });
  };

  return (
    <DetailClosedContext.Provider value={closed}>
    <Routes location={background ?? location}>
      <Route path="/login" element={<LoginPage />} />
      <Route path="/" element={<RootRedirect />} />
      <Route
        path="*"
        element={
          <RequireAuth>
            <AppLayout pages={PAGES} fallback={<RootRedirect />} />
          </RequireAuth>
        }
      />
    </Routes>
    {background && (
      <Routes>
        {DETAIL_ROUTES.map((r) => (
          <Route
            key={r.path}
            path={r.path}
            element={<DetailModal onClose={() => closeDetail(background)}>{only(r.roles, r.element)}</DetailModal>}
          />
        ))}
      </Routes>
    )}
    </DetailClosedContext.Provider>
  );
}
