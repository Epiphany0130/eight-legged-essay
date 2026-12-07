import React, { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { api, getToken, setToken } from '../api/client';
import type { AiQuotaStatus, UserInfo } from '../types';

interface AuthContextValue {
  user: UserInfo | null;
  quota: AiQuotaStatus | null;
  loading: boolean;
  loginSuccess: (token: string, user: UserInfo) => void;
  logout: () => void;
  refreshQuota: () => void;
}

const AuthContext = createContext<AuthContextValue>({
  user: null,
  quota: null,
  loading: true,
  loginSuccess: () => {},
  logout: () => {},
  refreshQuota: () => {},
});

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<UserInfo | null>(null);
  const [quota, setQuota] = useState<AiQuotaStatus | null>(null);
  const [loading, setLoading] = useState(true);

  const refreshQuota = useCallback(() => {
    if (!getToken()) return;
    api
      .getAiQuota()
      .then(setQuota)
      .catch(() => {});
  }, []);

  useEffect(() => {
    const token = getToken();
    if (!token) {
      setLoading(false);
      return;
    }
    api
      .me()
      .then((u) => {
        setUser(u);
        api.getAiQuota().then(setQuota).catch(() => {});
      })
      .catch(() => {
        setToken(null);
        setUser(null);
      })
      .finally(() => setLoading(false));
  }, []);

  const loginSuccess = (token: string, u: UserInfo) => {
    setToken(token);
    setUser(u);
    api.getAiQuota().then(setQuota).catch(() => {});
  };

  const logout = () => {
    setToken(null);
    setUser(null);
    setQuota(null);
  };

  return (
    <AuthContext.Provider value={{ user, quota, loading, loginSuccess, logout, refreshQuota }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  return useContext(AuthContext);
}
