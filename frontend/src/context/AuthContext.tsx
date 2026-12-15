import { createContext, ReactNode, useCallback, useContext, useEffect, useState } from 'react';
import {
  AuthResponse,
  fetchCurrentUser,
  loginUser,
  registerUser,
  resendVerificationEmail,
  UserSummary,
  verifyEmailToken
} from '../api/auth';
import { ApiError } from '../api/client';

const STORAGE_TOKEN_KEY = 'kinetic-auth-token';
const STORAGE_USER_KEY = 'kinetic-auth-user';

interface AuthContextValue {
  token: string | null;
  user: UserSummary | null;
  needsTokenRefreshAfterVerify: boolean;
  login: (email: string, password: string) => Promise<AuthResponse>;
  register: (
    email: string,
    password: string,
    fullName: string,
    phone: string
  ) => Promise<AuthResponse>;
  verifyToken: (verificationToken: string) => Promise<UserSummary>;
  resendVerification: (email: string) => Promise<string>;
  refreshUser: () => Promise<void>;
  logout: () => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [token, setToken] = useState<string | null>(() => {
    try {
      return localStorage.getItem(STORAGE_TOKEN_KEY);
    } catch {
      return null;
    }
  });

  const [user, setUser] = useState<UserSummary | null>(() => {
    try {
      const raw = localStorage.getItem(STORAGE_USER_KEY);
      return raw ? (JSON.parse(raw) as UserSummary) : null;
    } catch {
      return null;
    }
  });

  const [needsTokenRefreshAfterVerify, setNeedsTokenRefreshAfterVerify] = useState(false);

  const persistSession = useCallback((nextToken: string | null, nextUser: UserSummary | null) => {
    setToken(nextToken);
    setUser(nextUser);
    try {
      if (nextToken && nextUser) {
        localStorage.setItem(STORAGE_TOKEN_KEY, nextToken);
        localStorage.setItem(STORAGE_USER_KEY, JSON.stringify(nextUser));
      } else {
        localStorage.removeItem(STORAGE_TOKEN_KEY);
        localStorage.removeItem(STORAGE_USER_KEY);
      }
    } catch {
      // Ignore storage failures.
    }
  }, []);

  const logout = useCallback(() => {
    setNeedsTokenRefreshAfterVerify(false);
    persistSession(null, null);
  }, [persistSession]);

  const refreshUser = useCallback(async () => {
    if (!token) return;
    try {
      const latest = await fetchCurrentUser(token);
      persistSession(token, latest);
    } catch (err) {
      if (err instanceof ApiError && err.status === 401) {
        logout();
      }
    }
  }, [token, persistSession, logout]);

  useEffect(() => {
    if (!token) return;
    const controller = new AbortController();
    fetchCurrentUser(token, controller.signal)
      .then((latest) => persistSession(token, latest))
      .catch((err) => {
        if (err instanceof DOMException && err.name === 'AbortError') return;
        if (err instanceof ApiError && err.status === 401) {
          logout();
        }
      });
    return () => controller.abort();
  }, [token, persistSession, logout]);

  const login = useCallback(
    async (email: string, password: string) => {
      const res = await loginUser(email, password);
      setNeedsTokenRefreshAfterVerify(false);
      persistSession(res.accessToken, res.user);
      return res;
    },
    [persistSession]
  );

  const register = useCallback(
    async (email: string, password: string, fullName: string, phone: string) => {
      const res = await registerUser(email, password, fullName, phone);
      setNeedsTokenRefreshAfterVerify(false);
      persistSession(res.accessToken, res.user);
      return res;
    },
    [persistSession]
  );

  const verifyToken = useCallback(
    async (verificationToken: string) => {
      const verifiedUser = await verifyEmailToken(verificationToken);
      if (token && user && user.id === verifiedUser.id) {
        persistSession(token, verifiedUser);
        setNeedsTokenRefreshAfterVerify(true);
      }
      return verifiedUser;
    },
    [token, user, persistSession]
  );

  const resendVerification = useCallback(async (email: string) => {
    const res = await resendVerificationEmail(email);
    return res.message;
  }, []);

  return (
    <AuthContext.Provider
      value={{
        token,
        user,
        needsTokenRefreshAfterVerify,
        login,
        register,
        verifyToken,
        resendVerification,
        refreshUser,
        logout
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return ctx;
}
