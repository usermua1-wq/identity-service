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
