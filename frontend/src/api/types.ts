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

export interface Subject {
  id: string;
  name: string;
}

export interface Level {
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
  school: string;
  schoolGrade?: string | null;
  parentName?: string | null;
  parentPhone?: string | null;
  note?: string | null;
  status: StudentStatus;
  createdAt?: string | null;
}

export interface StudentInput {
  fullName: string;
  dob?: string | null;
  school: string;
  schoolGrade?: string;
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

export interface ClassInput {
  name: string;
  subjectId: string;
  levelId: string;
  teacherId: string;
  roomId: string;
  startDate: string;
  endDate: string;
  maxStudents: number;
  schedules: ScheduleSlot[];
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
