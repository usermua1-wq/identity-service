import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { onSessionProblem, tokenStore } from '../api/client';
import { authApi, profileApi } from '../api/endpoints';
import { ErrorCodes } from '../api/errors';
import type { LoginResult, User } from '../api/types';

interface AuthState {
  /** undefined while the saved session is being checked; null when logged out. */
  user: User | null | undefined;
  login: (username: string, password: string) => Promise<LoginResult>;
  logout: () => Promise<void>;
  reloadUser: () => Promise<User | null>;
}

const AuthContext = createContext<AuthState | undefined>(undefined);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null | undefined>(undefined);

  const reloadUser = useCallback(async () => {
    if (!tokenStore.get()) {
      setUser(null);
      return null;
    }
    try {
      const me = await profileApi.get();
      setUser(me);
      return me;
    } catch {
      tokenStore.clear();
      setUser(null);
      return null;
    }
  }, []);

  useEffect(() => {
    void reloadUser();
  }, [reloadUser]);

  useEffect(() => {
    onSessionProblem((code) => {
      if (code === ErrorCodes.PASSWORD_CHANGE_REQUIRED) {
        setUser((current) => (current ? { ...current, mustChangePassword: true } : current));
      } else {
        tokenStore.clear();
        setUser(null);
      }
    });
    return () => onSessionProblem(undefined);
  }, []);

  const login = useCallback(
    async (username: string, password: string) => {
      const result = await authApi.login(username, password);
      tokenStore.set(result.token);
      await reloadUser();
      return result;
    },
    [reloadUser],
  );

  const logout = useCallback(async () => {
    const token = tokenStore.get();
    tokenStore.clear();
    setUser(null);
    if (token) {
      try {
        await authApi.logout(token);
      } catch {
        // The token is gone locally either way.
      }
    }
  }, []);

  const value = useMemo(() => ({ user, login, logout, reloadUser }), [user, login, logout, reloadUser]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthState {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return context;
}
