import { describe, expect, it } from 'vitest';
import { homePathForRole, redirectFor } from './roles';

describe('homePathForRole', () => {
  it('sends each role to its own area', () => {
    expect(homePathForRole('ADMIN')).toBe('/admin');
    expect(homePathForRole('TEACHER')).toBe('/teacher');
    expect(homePathForRole('FAMILY')).toBe('/family');
  });
});

describe('redirectFor', () => {
  it('sends a user who must change the password to /change-password', () => {
    expect(redirectFor({ role: 'TEACHER', mustChangePassword: true }, ['TEACHER'], '/teacher')).toBe('/change-password');
    expect(redirectFor({ role: 'TEACHER', mustChangePassword: true }, undefined, '/change-password')).toBeNull();
  });

  it('keeps TEACHER and FAMILY out of /admin', () => {
    expect(redirectFor({ role: 'TEACHER', mustChangePassword: false }, ['ADMIN'], '/admin/users')).toBe('/teacher');
    expect(redirectFor({ role: 'FAMILY', mustChangePassword: false }, ['ADMIN'], '/admin')).toBe('/family');
  });

  it('lets a user into their own area', () => {
    expect(redirectFor({ role: 'ADMIN', mustChangePassword: false }, ['ADMIN'], '/admin')).toBeNull();
    expect(redirectFor({ role: 'FAMILY', mustChangePassword: false }, undefined, '/profile')).toBeNull();
  });
});
