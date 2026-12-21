import { describe, expect, it } from 'vitest';
import { apiPrefixes } from './queryLogs';

describe('apiPrefixes', () => {
  it('offers every prefix of every API name, broad to narrow', () => {
    const options = apiPrefixes([
      { service: 'identity-service', apiName: 'admin.classes.list', httpMethod: 'GET', pathPattern: '/admin/classes' },
      { service: 'identity-service', apiName: 'admin.classes.close', httpMethod: 'POST', pathPattern: '/admin/classes/{classId}/close' },
      { service: 'identity-service', apiName: 'auth.login', httpMethod: 'POST', pathPattern: '/auth/login' },
    ]);
    expect(options.map((o) => o.value)).toEqual([
      'admin',
      'admin.classes',
      'admin.classes.close',
      'admin.classes.list',
      'auth',
      'auth.login',
    ]);
    expect(options.find((o) => o.value === 'admin.classes')?.count).toBe(2);
    expect(options.find((o) => o.value === 'auth.login')?.api?.pathPattern).toBe('/auth/login');
  });
});
