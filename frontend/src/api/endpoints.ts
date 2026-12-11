import { api, unwrap } from './client';
import type { AuditLog, ContactInfo, LoginResult, Page, Role, User, UserCredential, UserStatus } from './types';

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
