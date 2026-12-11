import type { Role } from '../api/types';

/** After login each role goes to its own area. */
export function homePathForRole(role: Role): string {
  switch (role) {
    case 'ADMIN':
      return '/admin';
    case 'TEACHER':
      return '/teacher';
    case 'FAMILY':
      return '/family';
  }
}

export const ROLE_LABELS: Record<Role, string> = {
  ADMIN: 'Quản trị',
  TEACHER: 'Giáo viên',
  FAMILY: 'Phụ huynh / Học sinh',
};

/**
 * Where a logged-in user may go. Returns the path to redirect to, or null when the page is allowed.
 * The server enforces the same rules; this only keeps the UI from showing pages that would fail.
 */
export function redirectFor(
  user: { role: Role; mustChangePassword: boolean },
  allowedRoles: Role[] | undefined,
  currentPath: string,
): string | null {
  if (user.mustChangePassword && currentPath !== '/change-password') {
    return '/change-password';
  }
  if (allowedRoles && !allowedRoles.includes(user.role)) {
    return homePathForRole(user.role);
  }
  return null;
}
