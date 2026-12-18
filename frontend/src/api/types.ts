export type Role = 'ADMIN' | 'TEACHER' | 'FAMILY';
export type UserStatus = 'ACTIVE' | 'LOCKED';

export interface ApiResponse<T> {
  code: number;
  message?: string;
  result?: T;
}

export interface LoginResult {
  token: string;
  authenticated: boolean;
  role: Role;
  mustChangePassword: boolean;
}

export interface User {
  id: string;
  username: string;
  role: Role;
  status: UserStatus;
  mustChangePassword: boolean;
  lockedUntil?: string | null;
  lastLogin?: string | null;
  createdAt?: string | null;
  fullName?: string | null;
  phone?: string | null;
  email?: string | null;
}

export interface UserCredential {
  user: User;
  temporaryPassword: string;
}

export interface Page<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface AuditLog {
  id: number;
  userId?: string | null;
  username?: string | null;
  action: string;
  tableName: string;
  recordId?: string | null;
  oldValue?: string | null;
  newValue?: string | null;
  ip?: string | null;
  createdAt: string;
}

export interface ContactInfo {
  fullName?: string;
  phone?: string;
  email?: string;
}

// ----- Phase 2 -----

export type SubjectGrade = 'THCS' | 'THPT';

export interface Subject {
  id: string;
  name: string;
  /** School stage, added beyond the spec; null = chung. */
  grade?: SubjectGrade | null;
}

export interface Level {
  id: string;
  name: string;
  /** School stage, added beyond the spec: a class at this level only takes subjects of this stage. */
  grade?: SubjectGrade | null;
}

/** Not in the spec: the schools students attend, kept in the catalog. */
export interface School {
  id: string;
  name: string;
}

export interface Room {
  id: string;
  name: string;
  capacity: number;
}

export type TeacherType = 'FULL_TIME' | 'PART_TIME';
export type TeacherStatus = 'ACTIVE' | 'INACTIVE';
export type StudentStatus = 'ACTIVE' | 'INACTIVE';
export type ClassStatus = 'UPCOMING' | 'ACTIVE' | 'CLOSED';
export type EnrollmentStatus = 'TRIAL' | 'ACTIVE' | 'ON_HOLD' | 'LEFT';

export interface Teacher {
  id: string;
  userId: string;
  username: string;
  accountStatus: UserStatus;
  fullName?: string | null;
  phone?: string | null;
  email?: string | null;
  subjects: Subject[];
  type: TeacherType;
  status: TeacherStatus;
  createdAt?: string | null;
}

export interface TeacherCredential {
  teacher: Teacher;
  temporaryPassword: string;
}

export interface TeacherInput {
  fullName: string;
  phone?: string;
  email?: string;
  type: TeacherType;
  subjectIds: string[];
}

export interface Student {
  id: string;
  code: string;
  fullName: string;
  dob?: string | null;
  /** The school's catalog id; `school` is its name. */
  schoolId?: string | null;
  school: string;
  schoolGrade?: string | null;
  /** Not in the spec: the level the student studies at, used when enrolling. Null when not set. */
  level?: Level | null;
  parentName?: string | null;
  parentPhone?: string | null;
  note?: string | null;
  status: StudentStatus;
  createdAt?: string | null;
}

export interface StudentInput {
  fullName: string;
  dob?: string | null;
  schoolId: string;
  schoolGrade?: string;
  levelId?: string | null;
  parentName?: string;
  parentPhone?: string;
  note?: string;
  status?: StudentStatus;
}

/** weekday: 2 = Monday ... 8 = Sunday. Times "HH:mm". */
export interface ScheduleSlot {
  weekday: number;
  startTime: string;
  endTime: string;
}

export interface ClassInfo {
  id: string;
  name: string;
  subject: Subject;
  level: Level;
  teacher: { id: string; fullName: string };
  room: Room;
  startDate: string;
  endDate: string;
  maxStudents: number;
  enrolledCount: number;
  status: ClassStatus;
  schedules: ScheduleSlot[];
}

/** Open a class from a teaching registration (teacher, subject, level, dates and schedule come from it). */
export interface ClassInput {
  name: string;
  registrationId: string;
  roomId: string;
  maxStudents: number;
}

/** Edit a class: its hours come from its registration, so only these change. */
export interface ClassUpdateInput {
  name: string;
  roomId: string;
  maxStudents: number;
}

export type RegistrationStatus = 'OPEN' | 'USED' | 'EXPIRED';

/** A teacher's registered teaching time (beyond the spec): each weekday is one session a week. */
export interface TeachingRegistration {
  id: string;
  teacherId: string;
  teacherName: string;
  level: Level;
  subject: Subject;
  startTime: string;
  endTime: string;
  weekdays: number[];
  startDate: string;
  endDate: string;
  status: RegistrationStatus;
  classId?: string | null;
  className?: string | null;
}

export interface RegistrationInput {
  /** Admin only: the teacher registered for. */
  teacherId?: string;
  levelId: string;
  subjectId: string;
  startTime: string;
  endTime: string;
  weekdays: number[];
  startDate: string;
  endDate: string;
}

export interface Enrollment {
  id: string;
  studentId: string;
  studentCode: string;
  studentName: string;
  classId: string;
  className: string;
  joinedAt: string;
  leftAt?: string | null;
  status: EnrollmentStatus;
  discountPercent: number;
  discountReason?: DiscountReason | null;
  billableFrom?: string | null;
  transferredFromId?: string | null;
}

export interface ClassStudent {
  enrollmentId: string;
  studentId: string;
  code: string;
  fullName: string;
  dob?: string | null;
  school?: string | null;
  schoolGrade?: string | null;
  parentName?: string | null;
  parentPhone?: string | null;
  status: EnrollmentStatus;
  joinedAt: string;
}

export interface StudentProfile {
  id: string;
  code: string;
  fullName: string;
  dob?: string | null;
  school?: string | null;
  schoolGrade?: string | null;
  parentName?: string | null;
  parentPhone?: string | null;
  status: StudentStatus;
}

export interface StudentClass {
  enrollmentId: string;
  classId: string;
  className: string;
  subjectName: string;
  levelName: string;
  teacherName: string;
  roomName: string;
  startDate: string;
  endDate: string;
  classStatus: ClassStatus;
  status: EnrollmentStatus;
  joinedAt: string;
  schedules: ScheduleSlot[];
}

export interface ScheduleEntry {
  classId: string;
  className: string;
  subjectName: string;
  teacherId: string;
  teacherName: string;
  roomId: string;
  roomName: string;
  startDate: string;
  endDate: string;
  status: ClassStatus;
  weekday: number;
  startTime: string;
  endTime: string;
}

// ----- Phase 3: sessions, attendance, absences, notifications, reports -----

export type SessionType = 'REGULAR' | 'MAKEUP';
export type SessionStatus = 'SCHEDULED' | 'DONE' | 'CANCELLED';
export type AttendanceStatus = 'PRESENT' | 'LATE' | 'ABSENT_NOTIFIED' | 'ABSENT_UNNOTIFIED';
export type AbsenceStatus = 'ACTIVE' | 'CANCELLED';
export type NotificationType =
  | 'ABSENCE_ALERT'
  | 'MAKEUP_SCHEDULED'
  | 'MAKEUP_REMOVED'
  | 'INVOICE_ISSUED'
  | 'PAYMENT_REMINDER'
  | 'TEST_PUBLISHED'
  | 'SCORE_CHANGED'
  | 'LOW_SCORE'
  | 'HOMEWORK_MISSED'
  | 'PAYMENT_DUE_SOON'
  | 'ANNOUNCEMENT';

export interface Session {
  id: string;
  classId: string;
  className: string;
  subjectName: string;
  date: string;
  startTime: string;
  endTime: string;
  roomId: string;
  roomName: string;
  teacherId: string;
  teacherName: string;
  classTeacherName: string;
  substitute: boolean;
  type: SessionType;
  status: SessionStatus;
  wholeClass: boolean;
  moved: boolean;
  originDate?: string;
  originStartTime?: string;
  content?: string;
  note?: string;
}

export interface RosterEntry {
  studentId: string;
  code: string;
  fullName: string;
  guest: boolean;
  status?: AttendanceStatus | null;
  prefilled: boolean;
  note?: string | null;
  absenceReason?: string | null;
  markedAt?: string | null;
}

export interface SessionDetail {
  session: Session;
  roster: RosterEntry[];
  canMark: boolean;
  editableUntil?: string | null;
  seats: number;
}

export interface AttendanceItem {
  studentId: string;
  status: AttendanceStatus;
  note?: string;
}

export interface Absence {
  id: string;
  studentId: string;
  studentCode: string;
  studentName: string;
  session: Session;
  reason?: string | null;
  createdAt: string;
  status: AbsenceStatus;
  makeupSession?: Session | null;
}

export interface StudentSession {
  session: Session;
  absenceId?: string | null;
  makeupGuest: boolean;
  attendance?: AttendanceStatus | null;
}

export interface AttendanceCounts {
  present: number;
  late: number;
  absentNotified: number;
  absentUnnotified: number;
  total: number;
  rate?: number | null;
}

export interface StudentAttendance {
  month: string;
  totals: AttendanceCounts;
  records: { sessionId: string; date: string; startTime: string; className: string; status: AttendanceStatus; note?: string | null }[];
}

export interface AttendanceReport {
  from: string;
  to: string;
  classes: AttendanceReportRow[];
  students: AttendanceReportRow[];
}

export interface AttendanceReportRow {
  id: string;
  name: string;
  detail?: string | null;
  counts: AttendanceCounts;
}

export interface TeachingReport {
  month: string;
  teachers: { teacherId: string; fullName: string; doneSessions: number }[];
}

export interface AppNotification {
  id: number;
  type: NotificationType;
  title: string;
  message: string;
  studentId?: string | null;
  sessionId?: string | null;
  invoiceId?: string | null;
  announcementId?: string | null;
  createdAt: string;
  readAt?: string | null;
}

export interface RescheduleInput {
  date: string;
  startTime: string;
  endTime: string;
  roomId?: string;
  reason?: string;
}

export interface MakeupSessionInput {
  date: string;
  startTime: string;
  endTime: string;
  roomId?: string;
  teacherId?: string;
  wholeClass: boolean;
}

// ----- Phase 4: fees -----

export type FeeType = 'MONTHLY' | 'PER_SESSION';
export type InvoiceStatus = 'DRAFT' | 'ISSUED' | 'PARTIAL' | 'PAID' | 'OVERDUE' | 'VOID';
export type InvoiceLineKind = 'CHARGE' | 'ADJUSTMENT' | 'MANUAL';
export type PaymentMethod = 'CASH' | 'TRANSFER';
export type DiscountReason = 'SIBLING' | 'SCHOLARSHIP' | 'PREPAID' | 'OTHER';

export interface FeePlan {
  id: string;
  classId: string;
  type: FeeType;
  unitPrice: number;
  effectiveFrom: string;
}

export interface Invoice {
  id: string;
  code: string;
  studentId: string;
  studentCode: string;
  studentName: string;
  period: string;
  total: number;
  discount: number;
  previousDebt: number;
  amountDue: number;
  paidAmount: number;
  remaining: number;
  dueDate?: string | null;
  status: InvoiceStatus;
  issuedAt?: string | null;
  locked: boolean;
  voidReason?: string | null;
}

export interface InvoiceLine {
  id: string;
  kind: InvoiceLineKind;
  classId?: string | null;
  className?: string | null;
  period: string;
  description: string;
  feeType?: FeeType | null;
  billableSessions: number;
  plannedSessions: number;
  unitPrice: number;
  discountPercent: number;
  amount: number;
  discount: number;
  net: number;
  reason?: string | null;
}

export interface Payment {
  id: string;
  code: string;
  invoiceId: string;
  invoiceCode: string;
  period: string;
  studentCode: string;
  studentName: string;
  amount: number;
  method: PaymentMethod;
  paidAt: string;
  receivedByName?: string | null;
  note?: string | null;
}

export interface TransferInfo {
  bankName: string;
  bankAccount: string;
  bankHolder: string;
  note: string;
}

export interface InvoiceDetail {
  invoice: Invoice;
  lines: InvoiceLine[];
  payments: Payment[];
  transfer?: TransferInfo | null;
}

export interface InvoiceGeneration {
  period: string;
  created: number;
  updated: number;
  skipped: number;
  voided: number;
  classesWithoutPlan: string[];
}

export interface DebtReport {
  items: Invoice[];
  total: number;
  count: number;
}

export interface RevenueReport {
  month: string;
  billed: number;
  collected: number;
  outstanding: number;
  classes: { classId: string; className: string; billed: number }[];
}

// ----- Phase 5: learning -----

export type CommentType = 'SESSION' | 'MONTHLY';
export type HomeworkStatus = 'NOT_DONE' | 'DONE' | 'LATE';

export interface StudentComment {
  id: string;
  type: CommentType;
  classId: string;
  className: string;
  sessionId?: string | null;
  sessionDate?: string | null;
  period?: string | null;
  studentId: string;
  content: string;
  teacherName: string;
  createdAt: string;
  updatedAt?: string | null;
}

export interface CommentRow {
  studentId: string;
  code: string;
  fullName: string;
  commentId?: string | null;
  content?: string | null;
  teacherName?: string | null;
  updatedAt?: string | null;
}

export interface CommentSheet {
  sessionId?: string | null;
  classId: string;
  className: string;
  period?: string | null;
  canEdit: boolean;
  templates: string[];
  items: CommentRow[];
}

export interface Homework {
  id: string;
  classId: string;
  className: string;
  sessionId?: string | null;
  sessionDate?: string | null;
  title: string;
  description?: string | null;
  attachment?: string | null;
  assignedOn: string;
  dueDate: string;
  teacherName: string;
  markedCount: number;
  createdAt: string;
}

export interface HomeworkInput {
  title: string;
  description?: string;
  attachment?: string;
  dueDate: string;
  sessionId?: string;
}

export interface HomeworkDetail {
  homework: Homework;
  canEdit: boolean;
  items: { studentId: string; code: string; fullName: string; status?: HomeworkStatus | null; score?: number | null; comment?: string | null }[];
}

export interface HomeworkMark {
  studentId: string;
  status: HomeworkStatus;
  score?: number | null;
  comment?: string | null;
}

export interface ClassTest {
  id: string;
  classId: string;
  className: string;
  name: string;
  date: string;
  maxScore: number;
  published: boolean;
  publishedAt?: string | null;
  teacherName: string;
  scoredCount: number;
}

export interface TestDetail {
  test: ClassTest;
  canEdit: boolean;
  items: { studentId: string; code: string; fullName: string; score?: number | null }[];
}

export interface StudentScore {
  testId: string;
  classId: string;
  className: string;
  testName: string;
  date: string;
  maxScore: number;
  score: number;
  published: boolean;
}

export interface StudentHomework {
  homework: Homework;
  status?: HomeworkStatus | null;
  score?: number | null;
  comment?: string | null;
  overdue: boolean;
}

export interface JournalEntry {
  session: Session;
  attendance?: AttendanceStatus | null;
  comment?: string | null;
}

export interface ClassStats {
  classId: string;
  className: string;
  month: string;
  sessionsTaught: number;
  frequentAbsences: number;
  tests: ClassTest[];
  students: { studentId: string; code: string; fullName: string; scores: (number | null)[]; absences: number; absentOften: boolean }[];
}

// ----- Phase 6: announcements, messages, reports, settings, backups -----

export type AnnouncementScope = 'ALL' | 'CLASS' | 'SUBJECT' | 'DEBTORS';
export type AnnouncementAudience = 'FAMILIES' | 'TEACHERS' | 'BOTH';
export type AnnouncementStatus = 'SCHEDULED' | 'SENT' | 'CANCELLED';

export interface AnnouncementInput {
  title: string;
  content: string;
  attachment?: string | null;
  scope: AnnouncementScope;
  scopeRef?: string | null;
  audience?: AnnouncementAudience | null;
  requireAck: boolean;
  scheduledAt?: string | null;
}

export interface Announcement {
  id: string;
  title: string;
  content: string;
  attachment?: string | null;
  scope: AnnouncementScope;
  scopeRef?: string | null;
  scopeName: string;
  audience?: AnnouncementAudience | null;
  requireAck: boolean;
  scheduledAt?: string | null;
  sentAt?: string | null;
  status: AnnouncementStatus;
  senderName: string;
  createdAt: string;
  recipients: number;
  read: number;
  acknowledged: number;
}

export interface AnnouncementRecipient {
  userId: string;
  username: string;
  fullName?: string | null;
  role: Role;
  readAt?: string | null;
  ackAt?: string | null;
}

export interface AnnouncementDetail {
  announcement: Announcement;
  recipients: AnnouncementRecipient[];
}

export interface ReceivedAnnouncement {
  id: string;
  title: string;
  content: string;
  attachment?: string | null;
  senderName: string;
  scopeName: string;
  requireAck: boolean;
  sentAt: string;
  readAt?: string | null;
  ackAt?: string | null;
}

export interface Contact {
  userId: string;
  name: string;
  role: Role;
  detail?: string | null;
}

export interface Conversation {
  id: string;
  otherUserId: string;
  otherName: string;
  otherRole: Role;
  otherDetail?: string | null;
  lastMessage?: string | null;
  lastMessageAt?: string | null;
  unread: number;
  canSend: boolean;
}

export interface ChatMessage {
  id: number;
  senderId: string;
  mine: boolean;
  content: string;
  createdAt: string;
  readAt?: string | null;
}

export type SettingKey =
  | 'ABSENCE_NOTICE_LEAD_MINUTES'
  | 'MAX_MAKEUPS_PER_MONTH'
  | 'ATTENDANCE_EDIT_HOURS'
  | 'INVOICE_DAY'
  | 'INVOICE_DUE_DAYS'
  | 'FEE_REMINDER_DAYS'
  | 'LOW_SCORE_PERCENT'
  | 'FREQUENT_ABSENCES';

export interface Setting {
  key: SettingKey;
  value: number;
  defaultValue: number;
  min: number;
  max: number;
  changed: boolean;
  updatedAt?: string | null;
  updatedBy?: string | null;
}

export interface ClassOccupancyRow {
  classId: string;
  className: string;
  subjectName: string;
  teacherName?: string | null;
  status: ClassStatus;
  maxStudents: number;
  trial: number;
  active: number;
  onHold: number;
  seated: number;
  free: number;
}

export interface ClassOccupancyReport {
  classes: ClassOccupancyRow[];
  seated: number;
  capacity: number;
}

export interface StudentFlowRow {
  studentId: string;
  studentCode: string;
  studentName: string;
  date: string;
  classes: string;
}

export interface StudentFlowReport {
  month: string;
  newStudents: StudentFlowRow[];
  leftStudents: StudentFlowRow[];
}

export interface Backup {
  name: string;
  size: number;
  createdAt?: string | null;
}

/** Admin overview: active students by school grade (6–12 in order; `other` = no or another grade). */
export interface GradeStats {
  total: number;
  grades: { grade: number; count: number }[];
  other: number;
}
