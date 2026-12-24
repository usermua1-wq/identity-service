import axios from 'axios';
import { ErrorCodes } from './errors';
import type { ApiResponse } from './types';

const TOKEN_KEY = 'token';

export const tokenStore = {
  get: () => localStorage.getItem(TOKEN_KEY),
  set: (token: string) => localStorage.setItem(TOKEN_KEY, token),
  clear: () => localStorage.removeItem(TOKEN_KEY),
};

/**
 * One axios instance per backend service behind the gateway (/api/v1/<service>). They share the token and the
 * session handling below.
 */
function createClient(baseURL: string) {
  const client = axios.create({ baseURL });
  client.interceptors.request.use((config) => {
    const token = tokenStore.get();
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  });
  client.interceptors.response.use(undefined, onError);
  return client;
}

type Listener = (code: number) => void;
let sessionListener: Listener | undefined;

/** AuthContext registers here to react when the server ends the session or demands a password change. */
export function onSessionProblem(listener: Listener | undefined) {
  sessionListener = listener;
}

function onError(error: { response?: { data?: unknown }; config?: { url?: string } }) {
  const code = (error?.response?.data as ApiResponse<unknown> | undefined)?.code;
  const isLogin = String(error?.config?.url ?? '').includes('/auth/login');
  if (!isLogin && code !== undefined && sessionListener) {
    if (
      code === ErrorCodes.UNAUTHENTICATED ||
      code === ErrorCodes.ACCOUNT_LOCKED ||
      code === ErrorCodes.PASSWORD_CHANGE_REQUIRED
    ) {
      sessionListener(code);
    }
  }
  return Promise.reject(error);
}

/** Identity service: everything the services below don't do. */
export const api = createClient('/api/v1/identity');

/** Report service: AD-12 reports and Excel files (ADMIN). */
export const reportHttp = createClient('/api/v1/report');

/** Finance service: fee plans, invoices, payments, debts (ADMIN), a family's own invoices. */
export const financeHttp = createClient('/api/v1/finance');

/** Log service: query log search (ADMIN). */
export const logHttp = createClient('/api/v1/log');

export async function unwrap<T>(request: Promise<{ data: ApiResponse<T> }>): Promise<T> {
  const response = await request;
  return response.data.result as T;
}
