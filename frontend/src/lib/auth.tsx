import { useQueryClient } from '@tanstack/react-query';
import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { api, tokenStore, UNAUTHORIZED_EVENT } from './api';
import { keys, useMe } from './queries';
import type { AuthResponse, Profile } from './types';

interface AuthState {
  user: Profile | undefined;
  /** True while we have a token but have not loaded the profile yet. */
  loading: boolean;
  login: (email: string, password: string) => Promise<void>;
  register: (name: string, email: string, password: string) => Promise<void>;
  logout: () => void;
}

const AuthContext = createContext<AuthState | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const qc = useQueryClient();
  const [token, setToken] = useState(() => tokenStore.get());
  const me = useMe(!!token);

  const accept = useCallback(
    (res: AuthResponse) => {
      tokenStore.set(res.token);
      qc.clear();
      qc.setQueryData(keys.me, res.user);
      setToken(res.token);
    },
    [qc],
  );

  const logout = useCallback(() => {
    tokenStore.set(null);
    setToken(null);
    qc.clear();
  }, [qc]);

  useEffect(() => {
    window.addEventListener(UNAUTHORIZED_EVENT, logout);
    return () => window.removeEventListener(UNAUTHORIZED_EVENT, logout);
  }, [logout]);

  const value = useMemo<AuthState>(
    () => ({
      user: token ? me.data : undefined,
      loading: !!token && me.isPending,
      login: async (email, password) => accept(await api.post<AuthResponse>('/auth/login', { email, password })),
      register: async (name, email, password) =>
        accept(await api.post<AuthResponse>('/auth/register', { name, email, password })),
      logout,
    }),
    [token, me.data, me.isPending, accept, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

// eslint-disable-next-line react-refresh/only-export-components
export function useAuth(): AuthState {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside <AuthProvider>');
  return ctx;
}
