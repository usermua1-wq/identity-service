import { logHttp, unwrap } from './client';
import type { Page } from './types';

/** Log service (log-service/, see its TECHNICAL.md): one record per user action (API call) with the SQL it ran. ADMIN only. */

export type StatementType = 'SELECT' | 'INSERT' | 'UPDATE' | 'DELETE' | 'OTHER';

export interface QueryLogSummary {
  id: number;
  occurredAt: string;
  service: string;
  apiName?: string;
  httpMethod?: string;
  pathPattern?: string;
  path?: string;
  httpStatus?: number;
  requestId?: string;
  username?: string;
  queryCount: number;
  statementTypes: StatementType[];
  tables: string[];
  durationMs: number;
  success: boolean;
  error?: string;
}

export interface QueryParam {
  index: number;
  name: string;
  type: string | null;
  value: string | null;
}

/** One statement of an action, in the order they ran. */
export interface LoggedQuery {
  index: number;
  statementType: StatementType;
  tables: string[];
  durationMs: number;
  success: boolean;
  error?: string;
  prettySql: string;
  rawSql: string;
  params: QueryParam[];
}

export interface QueryLogDetail {
  summary: QueryLogSummary;
  queries: LoggedQuery[];
}

export interface QueryApi {
  service: string;
  apiName: string;
  httpMethod?: string;
  pathPattern?: string;
}

export interface QueryFacets {
  services: string[];
  apis: QueryApi[];
  tables: string[];
  statementTypes: StatementType[];
}

/** Every filter set narrows the result. `api` is an exact name or a prefix (admin, admin.classes, ...). */
export interface QueryLogFilter {
  from?: string;
  to?: string;
  service?: string;
  api?: string;
  httpMethod?: string;
  path?: string;
  statementType?: StatementType;
  table?: string;
  username?: string;
  requestId?: string;
  minDurationMs?: number;
  success?: boolean;
  text?: string;
  page?: number;
  size?: number;
}

export const queryLogApi = {
  search: (filter: QueryLogFilter) => unwrap<Page<QueryLogSummary>>(logHttp.get('/queries', { params: filter })),
  get: (id: number) => unwrap<QueryLogDetail>(logHttp.get(`/queries/${id}`)),
  facets: () => unwrap<QueryFacets>(logHttp.get('/facets')),
};

/**
 * Suggestions for the API filter: every name and every prefix of one (admin, admin.classes, admin.classes.list),
 * so a user can search as broadly or as precisely as they like. Prefixes come first, then full names.
 */
export function apiPrefixes(apis: QueryApi[]): { value: string; count: number; api?: QueryApi }[] {
  const counts = new Map<string, number>();
  const full = new Map<string, QueryApi>();
  for (const api of apis) {
    const parts = api.apiName.split('.');
    for (let i = 1; i <= parts.length; i++) {
      const prefix = parts.slice(0, i).join('.');
      counts.set(prefix, (counts.get(prefix) ?? 0) + (i === parts.length ? 0 : 1));
    }
    full.set(api.apiName, api);
  }
  return [...counts.entries()]
    .map(([value, count]) => ({ value, count, api: full.get(value) }))
    .sort((a, b) => a.value.localeCompare(b.value));
}
