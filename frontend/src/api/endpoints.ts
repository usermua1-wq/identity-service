import { api, financeHttp, reportHttp, unwrap } from './client';
import type {
  Announcement,
  AnnouncementDetail,
  AnnouncementInput,
  GradeStats,
  ClassUpdateInput,
  RegistrationInput,
  RegistrationStatus,
  TeachingRegistration,
  Backup,
  ChatMessage,
  ClassOccupancyReport,
  Contact,
  Conversation,
  ReceivedAnnouncement,
  Setting,
  SettingKey,
  StudentFlowReport,
} from './types';
import type {
  AuditLog,
  ClassStats,
  ClassTest,
  CommentSheet,
  Homework,
  HomeworkDetail,
  HomeworkInput,
  HomeworkMark,
  JournalEntry,
  StudentComment,
  StudentHomework,
  StudentScore,
  TestDetail,
  ClassInfo,
  ClassInput,
  ClassStatus,
  ClassStudent,
  ContactInfo,
  Enrollment,
  Level,
  LoginResult,
  Page,
  Role,
  Room,
  School,
  AbsenceStatus,
  DebtReport,
  DiscountReason,
  FeePlan,
  FeeType,
  InvoiceDetail,
  InvoiceGeneration,
  InvoiceStatus,
  PaymentMethod,
  RevenueReport,
  Payment,
  Invoice,
  Absence,
  AppNotification,
  AttendanceItem,
  AttendanceReport,
  MakeupSessionInput,
  RescheduleInput,
  ScheduleEntry,
  Session,
  SessionDetail,
  StudentAttendance,
  StudentSession,
  TeachingReport,
  Student,
  StudentClass,
  StudentInput,
  StudentProfile,
  StudentStatus,
  Subject,
  SubjectGrade,
  Teacher,
  TeacherCredential,
  TeacherInput,
  TeacherStatus,
  User,
  UserCredential,
  UserStatus,
} from './types';

export const authApi = {
  login: (username: string, password: string) =>
    unwrap<LoginResult>(api.post('/auth/login', { username, password })),
  logout: (token: string) => unwrap<void>(api.post('/auth/logout', { token })),
};

export const profileApi = {
  get: () => unwrap<User>(api.get('/me')),
  update: (contact: ContactInfo) => unwrap<User>(api.put('/me', contact)),
  changePassword: (currentPassword: string, newPassword: string) =>
    unwrap<void>(api.post('/me/change-password', { currentPassword, newPassword })),
};

export interface UserFilter {
  role?: Role;
  status?: UserStatus;
  q?: string;
  page?: number;
  size?: number;
}

export const usersApi = {
  list: (filter: UserFilter) => unwrap<Page<User>>(api.get('/admin/users', { params: filter })),
  create: (body: ContactInfo & { username: string; role: Role }) =>
    unwrap<UserCredential>(api.post('/admin/users', body)),
  update: (id: string, contact: ContactInfo) => unwrap<User>(api.put(`/admin/users/${id}`, contact)),
  lock: (id: string) => unwrap<User>(api.post(`/admin/users/${id}/lock`)),
  unlock: (id: string) => unwrap<User>(api.post(`/admin/users/${id}/unlock`)),
  resetPassword: (id: string) => unwrap<UserCredential>(api.post(`/admin/users/${id}/reset-password`)),
};

export interface AuditFilter {
  userId?: string;
  table?: string;
  from?: string;
  to?: string;
  page?: number;
  size?: number;
}

export const auditApi = {
  list: (filter: AuditFilter) => unwrap<Page<AuditLog>>(api.get('/admin/audit-logs', { params: filter })),
  tables: () => unwrap<string[]>(api.get('/admin/audit-logs/tables')),
};

// ----- Phase 2 -----

export const catalogApi = {
  subjects: () => unwrap<Subject[]>(api.get('/admin/subjects')),
  createSubject: (name: string, grade?: SubjectGrade | null) =>
    unwrap<Subject>(api.post('/admin/subjects', { name, grade: grade ?? null })),
  updateSubject: (id: string, name: string, grade?: SubjectGrade | null) =>
    unwrap<Subject>(api.put(`/admin/subjects/${id}`, { name, grade: grade ?? null })),
  deleteSubject: (id: string) => unwrap<void>(api.delete(`/admin/subjects/${id}`)),
  levels: () => unwrap<Level[]>(api.get('/admin/levels')),
  createLevel: (name: string, grade?: SubjectGrade | null) =>
    unwrap<Level>(api.post('/admin/levels', { name, grade: grade ?? null })),
  updateLevel: (id: string, name: string, grade?: SubjectGrade | null) =>
    unwrap<Level>(api.put(`/admin/levels/${id}`, { name, grade: grade ?? null })),
  deleteLevel: (id: string) => unwrap<void>(api.delete(`/admin/levels/${id}`)),
  rooms: () => unwrap<Room[]>(api.get('/admin/rooms')),
  createRoom: (body: { name: string; capacity: number }) => unwrap<Room>(api.post('/admin/rooms', body)),
  updateRoom: (id: string, body: { name: string; capacity: number }) => unwrap<Room>(api.put(`/admin/rooms/${id}`, body)),
  deleteRoom: (id: string) => unwrap<void>(api.delete(`/admin/rooms/${id}`)),
  schools: () => unwrap<School[]>(api.get('/admin/schools')),
  createSchool: (name: string) => unwrap<School>(api.post('/admin/schools', { name })),
  updateSchool: (id: string, name: string) => unwrap<School>(api.put(`/admin/schools/${id}`, { name })),
  deleteSchool: (id: string) => unwrap<void>(api.delete(`/admin/schools/${id}`)),
};

export interface TeacherFilter {
  q?: string;
  status?: TeacherStatus;
  subjectId?: string;
  page?: number;
  size?: number;
}

export const teachersApi = {
  list: (filter: TeacherFilter) => unwrap<Page<Teacher>>(api.get('/admin/teachers', { params: filter })),
  get: (id: string) => unwrap<Teacher>(api.get(`/admin/teachers/${id}`)),
  create: (body: TeacherInput) => unwrap<TeacherCredential>(api.post('/admin/teachers', body)),
  update: (id: string, body: TeacherInput) => unwrap<Teacher>(api.put(`/admin/teachers/${id}`, body)),
  /** replacements: class id → id of the teacher who takes the class over. */
  deactivate: (id: string, replacements: Record<string, string>) =>
    unwrap<Teacher>(api.post(`/admin/teachers/${id}/deactivate`, { replacements })),
  activate: (id: string) => unwrap<Teacher>(api.post(`/admin/teachers/${id}/activate`)),
};

export interface StudentFilter {
  q?: string;
  status?: StudentStatus;
  levelId?: string;
  /** Students whose level is in this school stage. */
  levelGrade?: SubjectGrade;
  schoolId?: string;
  birthYear?: number;
  page?: number;
  size?: number;
}

export const studentsApi = {
  list: (filter: StudentFilter) => unwrap<Page<Student>>(api.get('/admin/students', { params: filter })),
  get: (id: string) => unwrap<Student>(api.get(`/admin/students/${id}`)),
  create: (body: StudentInput) => unwrap<Student>(api.post('/admin/students', body)),
  update: (id: string, body: StudentInput) => unwrap<Student>(api.put(`/admin/students/${id}`, body)),
  enrollments: (id: string) => unwrap<Enrollment[]>(api.get(`/admin/students/${id}/enrollments`)),
  accounts: (id: string) => unwrap<User[]>(api.get(`/admin/students/${id}/accounts`)),
  accountSuggestions: (id: string) => unwrap<User[]>(api.get(`/admin/students/${id}/account-suggestions`)),
  linkAccount: (id: string, userId: string) => unwrap<User>(api.post(`/admin/students/${id}/accounts`, { userId })),
  createAccount: (id: string, body: { username?: string; fullName?: string }) =>
    unwrap<UserCredential>(api.post(`/admin/students/${id}/accounts/new`, body)),
  unlinkAccount: (id: string, userId: string) => unwrap<void>(api.delete(`/admin/students/${id}/accounts/${userId}`)),
};

export interface ClassFilter {
  q?: string;
  status?: ClassStatus;
  teacherId?: string;
  roomId?: string;
  subjectId?: string;
  page?: number;
  size?: number;
}

export const classesApi = {
  list: (filter: ClassFilter) => unwrap<Page<ClassInfo>>(api.get('/admin/classes', { params: filter })),
  get: (id: string) => unwrap<ClassInfo>(api.get(`/admin/classes/${id}`)),
  create: (body: ClassInput) => unwrap<ClassInfo>(api.post('/admin/classes', body)),
  update: (id: string, body: ClassUpdateInput) => unwrap<ClassInfo>(api.put(`/admin/classes/${id}`, body)),
  close: (id: string) => unwrap<ClassInfo>(api.post(`/admin/classes/${id}/close`)),
  students: (id: string, history = false) =>
    unwrap<Enrollment[]>(api.get(`/admin/classes/${id}/students`, { params: { history } })),
  timetable: (filter: { roomId?: string; teacherId?: string }) =>
    unwrap<ScheduleEntry[]>(api.get('/admin/timetable', { params: filter })),
};

export const enrollmentsApi = {
  enroll: (body: {
    studentId: string;
    classId: string;
    trial?: boolean;
    joinedAt?: string;
    discountPercent?: number;
    discountReason?: DiscountReason;
  }) =>
    unwrap<Enrollment>(api.post('/admin/enrollments', body)),
  activate: (id: string) => unwrap<Enrollment>(api.post(`/admin/enrollments/${id}/activate`)),
  hold: (id: string) => unwrap<Enrollment>(api.post(`/admin/enrollments/${id}/hold`)),
  resume: (id: string) => unwrap<Enrollment>(api.post(`/admin/enrollments/${id}/resume`)),
  leave: (id: string, date?: string) => unwrap<Enrollment>(api.post(`/admin/enrollments/${id}/leave`, { date })),
  transfer: (id: string, toClassId: string, date?: string) =>
    unwrap<Enrollment>(api.post(`/admin/enrollments/${id}/transfer`, { toClassId, date })),
  discount: (id: string, discountPercent: number, reason?: DiscountReason) =>
    unwrap<Enrollment>(api.put(`/admin/enrollments/${id}/discount`, { discountPercent, reason })),
};

export const teacherPortalApi = {
  profile: () => unwrap<Teacher>(api.get('/teacher/profile')),
  levels: () => unwrap<Level[]>(api.get('/teacher/levels')),
  classes: () => unwrap<ClassInfo[]>(api.get('/teacher/classes')),
  getClass: (id: string) => unwrap<ClassInfo>(api.get(`/teacher/classes/${id}`)),
  students: (id: string) => unwrap<ClassStudent[]>(api.get(`/teacher/classes/${id}/students`)),
  sessions: (from: string, to: string) => unwrap<Session[]>(api.get('/teacher/sessions', { params: { from, to } })),
  session: (id: string) => unwrap<SessionDetail>(api.get(`/teacher/sessions/${id}`)),
  mark: (id: string, items: AttendanceItem[]) =>
    unwrap<SessionDetail>(api.put(`/teacher/sessions/${id}/attendance`, { items })),
  close: (id: string, content: string) => unwrap<Session>(api.post(`/teacher/sessions/${id}/close`, { content })),
};

export const familyApi = {
  students: () => unwrap<StudentProfile[]>(api.get('/family/students')),
  classes: (studentId: string) => unwrap<StudentClass[]>(api.get(`/family/students/${studentId}/classes`)),
};

export const familySessionsApi = {
  sessions: (studentId: string, from: string, to: string) =>
    unwrap<StudentSession[]>(api.get(`/family/students/${studentId}/sessions`, { params: { from, to } })),
  attendance: (studentId: string, month: string) =>
    unwrap<StudentAttendance>(api.get(`/family/students/${studentId}/attendance`, { params: { month } })),
  absences: (studentId: string) => unwrap<Absence[]>(api.get(`/family/students/${studentId}/absences`)),
  report: (studentId: string, sessionIds: string[], reason?: string) =>
    unwrap<Absence[]>(api.post(`/family/students/${studentId}/absences`, { sessionIds, reason })),
  cancel: (absenceId: string) => unwrap<Absence>(api.post(`/family/absences/${absenceId}/cancel`)),
};

export const sessionsApi = {
  list: (params: { from: string; to: string; classId?: string; teacherId?: string; roomId?: string }) =>
    unwrap<Session[]>(api.get('/admin/sessions', { params })),
  get: (id: string) => unwrap<SessionDetail>(api.get(`/admin/sessions/${id}`)),
  generate: (from: string, to: string, classId?: string) =>
    unwrap<{ created: number }>(api.post('/admin/sessions/generate', { from, to, classId })),
  cancel: (id: string, reason?: string) => unwrap<Session>(api.post(`/admin/sessions/${id}/cancel`, { reason })),
  reschedule: (id: string, input: RescheduleInput) =>
    unwrap<Session>(api.post(`/admin/sessions/${id}/reschedule`, input)),
  substitute: (id: string, teacherId: string) =>
    unwrap<Session>(api.post(`/admin/sessions/${id}/substitute`, { teacherId })),
  mark: (id: string, items: AttendanceItem[]) =>
    unwrap<SessionDetail>(api.put(`/admin/sessions/${id}/attendance`, { items })),
  close: (id: string, content: string) => unwrap<Session>(api.post(`/admin/sessions/${id}/close`, { content })),
  createMakeup: (classId: string, input: MakeupSessionInput) =>
    unwrap<Session>(api.post(`/admin/classes/${classId}/sessions`, input)),
};

export const absencesApi = {
  search: (params: { status?: AbsenceStatus; hasMakeup?: boolean; classId?: string; from?: string; to?: string; page?: number; size?: number }) =>
    unwrap<Page<Absence>>(api.get('/admin/absence-notices', { params })),
  makeupOptions: (id: string) => unwrap<Session[]>(api.get(`/admin/absence-notices/${id}/makeup-options`)),
  assignMakeup: (id: string, sessionId: string) =>
    unwrap<Absence>(api.put(`/admin/absence-notices/${id}/makeup`, { sessionId })),
  removeMakeup: (id: string) => unwrap<Absence>(api.delete(`/admin/absence-notices/${id}/makeup`)),
};

export const reportsApi = {
  attendance: (from: string, to: string, classId?: string) =>
    unwrap<AttendanceReport>(reportHttp.get('/attendance', { params: { from, to, classId } })),
  teaching: (month: string) => unwrap<TeachingReport>(reportHttp.get('/teaching', { params: { month } })),
  classes: () => unwrap<ClassOccupancyReport>(reportHttp.get('/classes')),
  students: (month: string) => unwrap<StudentFlowReport>(reportHttp.get('/students', { params: { month } })),
  revenue: (month: string) => unwrap<RevenueReport>(reportHttp.get('/revenue', { params: { month } })),
  /** AD-12: downloads the report as .xlsx (classes, students, attendance, revenue, debts, teaching). */
  exportExcel: (type: string, params: Record<string, string | undefined>) =>
    download(`/${type}/export`, params, reportHttp),
};

export const notificationsApi = {
  list: (page = 0, size = 20) => unwrap<Page<AppNotification>>(api.get('/me/notifications', { params: { page, size } })),
  unreadCount: () => unwrap<{ unread: number }>(api.get('/me/notifications/unread-count')),
  markRead: (id: number) => unwrap<AppNotification>(api.post(`/me/notifications/${id}/read`)),
  markAllRead: () => unwrap<void>(api.post('/me/notifications/read-all')),
};

export const feesApi = {
  plans: (classId: string) => unwrap<FeePlan[]>(financeHttp.get(`/admin/classes/${classId}/fee-plans`)),
  createPlan: (classId: string, body: { type: FeeType; unitPrice: number; effectiveFrom: string }) =>
    unwrap<FeePlan>(financeHttp.post(`/admin/classes/${classId}/fee-plans`, body)),
  deletePlan: (classId: string, planId: string) => unwrap<void>(financeHttp.delete(`/admin/classes/${classId}/fee-plans/${planId}`)),
  invoices: (params: { period?: string; status?: InvoiceStatus; classId?: string; q?: string; page?: number; size?: number }) =>
    unwrap<Page<Invoice>>(financeHttp.get('/admin/invoices', { params })),
  invoice: (id: string) => unwrap<InvoiceDetail>(financeHttp.get(`/admin/invoices/${id}`)),
  generate: (period: string) => unwrap<InvoiceGeneration>(financeHttp.post('/admin/invoices/generate', { period })),
  issue: (id: string) => unwrap<Invoice>(financeHttp.post(`/admin/invoices/${id}/issue`)),
  issueAll: (period: string) => unwrap<{ issued: number }>(financeHttp.post('/admin/invoices/issue-all', { period })),
  voidInvoice: (id: string, reason: string) => unwrap<Invoice>(financeHttp.post(`/admin/invoices/${id}/void`, { reason })),
  addLine: (id: string, body: { description: string; amount: number; reason: string }) =>
    unwrap<InvoiceDetail>(financeHttp.post(`/admin/invoices/${id}/lines`, body)),
  removeLine: (id: string, lineId: string) => unwrap<InvoiceDetail>(financeHttp.delete(`/admin/invoices/${id}/lines/${lineId}`)),
  pay: (id: string, body: { amount: number; method: PaymentMethod; paidAt?: string; note?: string }) =>
    unwrap<Payment>(financeHttp.post(`/admin/invoices/${id}/payments`, body)),
  receipt: (paymentId: string) => unwrap<Payment>(financeHttp.get(`/admin/payments/${paymentId}`)),
  debts: (params: { period?: string; classId?: string }) => unwrap<DebtReport>(financeHttp.get('/admin/debts', { params })),
  remind: (invoiceIds?: string[]) => unwrap<{ reminded: number }>(financeHttp.post('/admin/debts/remind', { invoiceIds })),
};

export const familyFeesApi = {
  invoices: (studentId: string) => unwrap<Invoice[]>(financeHttp.get(`/family/students/${studentId}/invoices`)),
  payments: (studentId: string) => unwrap<Payment[]>(financeHttp.get(`/family/students/${studentId}/payments`)),
  invoice: (id: string) => unwrap<InvoiceDetail>(financeHttp.get(`/family/invoices/${id}`)),
};

type CommentInput = { studentId: string; content: string };
type TestInput = { name: string; date: string; maxScore?: number };

/** GV-06/07/08/11: the teacher writes; the same reads exist under /admin for the Admin (read only). */
export const learningApi = {
  sessionComments: (sessionId: string) => unwrap<CommentSheet>(api.get(`/teacher/sessions/${sessionId}/comments`)),
  saveSessionComments: (sessionId: string, items: CommentInput[]) =>
    unwrap<CommentSheet>(api.put(`/teacher/sessions/${sessionId}/comments`, { items })),
  monthly: (classId: string, month: string) =>
    unwrap<CommentSheet>(api.get(`/teacher/classes/${classId}/monthly-comments`, { params: { month } })),
  saveMonthly: (classId: string, month: string, items: CommentInput[]) =>
    unwrap<CommentSheet>(api.put(`/teacher/classes/${classId}/monthly-comments`, { items }, { params: { month } })),
  homework: (classId: string) => unwrap<Homework[]>(api.get(`/teacher/classes/${classId}/homework`)),
  createHomework: (classId: string, body: HomeworkInput) =>
    unwrap<Homework>(api.post(`/teacher/classes/${classId}/homework`, body)),
  homeworkDetail: (id: string) => unwrap<HomeworkDetail>(api.get(`/teacher/homework/${id}`)),
  updateHomework: (id: string, body: HomeworkInput) => unwrap<Homework>(api.put(`/teacher/homework/${id}`, body)),
  deleteHomework: (id: string) => unwrap<void>(api.delete(`/teacher/homework/${id}`)),
  markHomework: (id: string, items: HomeworkMark[]) =>
    unwrap<HomeworkDetail>(api.put(`/teacher/homework/${id}/results`, { items })),
  tests: (classId: string) => unwrap<ClassTest[]>(api.get(`/teacher/classes/${classId}/tests`)),
  createTest: (classId: string, body: TestInput) => unwrap<ClassTest>(api.post(`/teacher/classes/${classId}/tests`, body)),
  test: (id: string) => unwrap<TestDetail>(api.get(`/teacher/tests/${id}`)),
  updateTest: (id: string, body: TestInput) => unwrap<ClassTest>(api.put(`/teacher/tests/${id}`, body)),
  deleteTest: (id: string) => unwrap<void>(api.delete(`/teacher/tests/${id}`)),
  saveScores: (id: string, items: { studentId: string; score: number | null }[]) =>
    unwrap<TestDetail>(api.put(`/teacher/tests/${id}/scores`, { items })),
  publish: (id: string) => unwrap<TestDetail>(api.post(`/teacher/tests/${id}/publish`)),
  stats: (classId: string, month: string) =>
    unwrap<ClassStats>(api.get(`/teacher/classes/${classId}/stats`, { params: { month } })),
};

export const adminLearningApi = {
  sessionComments: (sessionId: string) => unwrap<CommentSheet>(api.get(`/admin/sessions/${sessionId}/comments`)),
  monthly: (classId: string, month: string) =>
    unwrap<CommentSheet>(api.get(`/admin/classes/${classId}/monthly-comments`, { params: { month } })),
  homework: (classId: string) => unwrap<Homework[]>(api.get(`/admin/classes/${classId}/homework`)),
  homeworkDetail: (id: string) => unwrap<HomeworkDetail>(api.get(`/admin/homework/${id}`)),
  tests: (classId: string) => unwrap<ClassTest[]>(api.get(`/admin/classes/${classId}/tests`)),
  test: (id: string) => unwrap<TestDetail>(api.get(`/admin/tests/${id}`)),
  studentComments: (studentId: string) => unwrap<StudentComment[]>(api.get(`/admin/students/${studentId}/comments`)),
  studentScores: (studentId: string) => unwrap<StudentScore[]>(api.get(`/admin/students/${studentId}/scores`)),
};

export const familyLearningApi = {
  comments: (studentId: string) => unwrap<StudentComment[]>(api.get(`/family/students/${studentId}/comments`)),
  homework: (studentId: string) => unwrap<StudentHomework[]>(api.get(`/family/students/${studentId}/homework`)),
  scores: (studentId: string) => unwrap<StudentScore[]>(api.get(`/family/students/${studentId}/scores`)),
  journal: (studentId: string, month: string) =>
    unwrap<JournalEntry[]>(api.get(`/family/students/${studentId}/journal`, { params: { month } })),
};

/** Downloads a file answer (Excel, backup) with the token, under the server's file name. */
export async function download(url: string, params?: Record<string, string | undefined>, client = api) {
  const response = await client.get(url, { params, responseType: 'blob' });
  const disposition = String(response.headers['content-disposition'] ?? '');
  const name =
    /filename\*=UTF-8''([^;]+)/i.exec(disposition)?.[1] ?? /filename="?([^";]+)"?/i.exec(disposition)?.[1] ?? 'download';
  const href = URL.createObjectURL(response.data as Blob);
  const a = document.createElement('a');
  a.href = href;
  a.download = decodeURIComponent(name);
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(href);
}

/** AD-11 (base '/admin') and GV-09 (base '/teacher'): the same endpoints. */
export const announcementsApi = (base: '/admin' | '/teacher') => ({
  list: (page = 0, size = 20) =>
    unwrap<Page<Announcement>>(api.get(`${base}/announcements`, { params: { page, size } })),
  get: (id: string) => unwrap<AnnouncementDetail>(api.get(`${base}/announcements/${id}`)),
  create: (body: AnnouncementInput) => unwrap<Announcement>(api.post(`${base}/announcements`, body)),
  cancel: (id: string) => unwrap<Announcement>(api.post(`${base}/announcements/${id}/cancel`)),
});

/** PH-09: announcements the user received. */
export const myAnnouncementsApi = {
  list: (page = 0, size = 20) =>
    unwrap<Page<ReceivedAnnouncement>>(api.get('/me/announcements', { params: { page, size } })),
  read: (id: string) => unwrap<ReceivedAnnouncement>(api.post(`/me/announcements/${id}/read`)),
  ack: (id: string) => unwrap<ReceivedAnnouncement>(api.post(`/me/announcements/${id}/ack`)),
};

/** GV-10 / PH-10. */
export const messagesApi = {
  contacts: () => unwrap<Contact[]>(api.get('/me/contacts')),
  conversations: () => unwrap<Conversation[]>(api.get('/me/conversations')),
  unreadCount: () => unwrap<{ unread: number }>(api.get('/me/conversations/unread-count')),
  open: (userId: string) => unwrap<Conversation>(api.post('/me/conversations', { userId })),
  messages: (id: string, page = 0, size = 50) =>
    unwrap<Page<ChatMessage>>(api.get(`/me/conversations/${id}/messages`, { params: { page, size } })),
  send: (id: string, content: string) => unwrap<ChatMessage>(api.post(`/me/conversations/${id}/messages`, { content })),
};

/** AD-13. */
export const systemApi = {
  settings: () => unwrap<Setting[]>(api.get('/admin/settings')),
  saveSettings: (values: Partial<Record<SettingKey, number | null>>) =>
    unwrap<Setting[]>(api.put('/admin/settings', { values })),
  backups: () => unwrap<Backup[]>(api.get('/admin/backups')),
  backup: () => unwrap<Backup>(api.post('/admin/backups')),
  downloadBackup: (name: string) => download(`/admin/backups/${name}`),
};

export const dashboardApi = {
  studentsByGrade: () => unwrap<GradeStats>(api.get('/admin/dashboard/students-by-grade')),
};

/**
 * Teaching registrations (beyond the spec). The same calls under /teacher (own) and /admin (everyone's, and the Admin
 * may register for a teacher with teacherId).
 */
export function registrationsApi(mode: 'admin' | 'teacher') {
  const base = `/${mode}/registrations`;
  return {
    list: (filter: { teacherId?: string; status?: RegistrationStatus } = {}) =>
      unwrap<TeachingRegistration[]>(api.get(base, { params: filter })),
    create: (body: RegistrationInput) => unwrap<TeachingRegistration>(api.post(base, body)),
    update: (id: string, body: RegistrationInput) => unwrap<TeachingRegistration>(api.put(`${base}/${id}`, body)),
    remove: (id: string) => unwrap<void>(api.delete(`${base}/${id}`)),
  };
}
