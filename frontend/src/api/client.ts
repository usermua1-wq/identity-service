import axios from 'axios';
import { ErrorCodes } from './errors';
import type { ApiResponse } from './types';

const TOKEN_KEY = 'token';

export const tokenStore = {
  get: () => localStorage.getItem(TOKEN_KEY),
  set: (token: string) => localStorage.setItem(TOKEN_KEY, token),
  clear: () => localStorage.removeItem(TOKEN_KEY),
};

export const api = axios.create({ baseURL: '/api/v1/identity' });

api.interceptors.request.use((config) => {
  const token = tokenStore.get();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

type Listener = (code: number) => void;
let sessionListener: Listener | undefined;

/** AuthContext registers here to react when the server ends the session or demands a password change. */
export function onSessionProblem(listener: Listener | undefined) {
  sessionListener = listener;
}

api.interceptors.response.use(undefined, (error) => {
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
});

export async function unwrap<T>(request: Promise<{ data: ApiResponse<T> }>): Promise<T> {
  const response = await request;
  return response.data.result as T;
}
