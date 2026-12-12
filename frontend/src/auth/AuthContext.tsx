import { createContext, startTransition, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { configureClient } from '../api/client';
import { authApi } from '../api/services';
import type { AuthResponse, LoginRequest, RegisterRequest, UserResponse } from '../api/types';

export const SESSION_KEY = 'blossom.session';

export interface Session {
  accessToken: string;
  expiresAt: string;
  user: UserResponse;
}

export function loadSession(now = Date.now()): Session | null {
  try {
    const raw = localStorage.getItem(SESSION_KEY);
    if (!raw) return null;
    const session = JSON.parse(raw) as Session;
    if (!session.accessToken || new Date(session.expiresAt).getTime() <= now) {
      localStorage.removeItem(SESSION_KEY);
      return null;
    }
    return session;
  } catch {
    localStorage.removeItem(SESSION_KEY);
    return null;
  }
}

function toSession(auth: AuthResponse): Session {
  return { accessToken: auth.accessToken, expiresAt: auth.expiresAt, user: auth.user };
}

interface AuthContextValue {
  user: UserResponse | null;
  isAuthenticated: boolean;
  isAdmin: boolean;
  /** La última sesión terminó por expiración (o 401), no por logout. */
  sessionExpired: boolean;
  login: (body: LoginRequest) => Promise<UserResponse>;
  register: (body: RegisterRequest) => Promise<UserResponse>;
  logout: () => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [session, setSession] = useState<Session | null>(() => loadSession());
  const [sessionExpired, setSessionExpired] = useState(false);
  const sessionRef = useRef(session);
  sessionRef.current = session;
  const navigate = useNavigate();
  const location = useLocation();
  const locationRef = useRef(location);
  locationRef.current = location;

  const save = useCallback((next: Session | null) => {
    if (next) localStorage.setItem(SESSION_KEY, JSON.stringify(next));
    else localStorage.removeItem(SESSION_KEY);
    sessionRef.current = next;
    setSession(next);
    setSessionExpired(false);
  }, []);

  const expire = useCallback(() => {
    if (!sessionRef.current) return;
    save(null);
    setSessionExpired(true);
    const { pathname, search } = locationRef.current;
    navigate('/login?expired=1', { replace: true, state: { from: pathname + search } });
  }, [navigate, save]);

  // El cliente HTTP lee el token de aquí y avisa de los 401. Se configura durante el render, y no en un
  // efecto, porque los efectos de los hijos (p. ej. la carga del carrito) se ejecutan antes que los del padre.
  const expireRef = useRef(expire);
  expireRef.current = expire;
  useState(() =>
    configureClient({
      getToken: () => sessionRef.current?.accessToken ?? null,
      onUnauthorized: () => expireRef.current(),
    }),
  );

  // Cierra la sesión cuando llega expiresAt, aunque no haya peticiones.
  useEffect(() => {
    if (!session) return;
    const ms = new Date(session.expiresAt).getTime() - Date.now();
    if (ms > 2 ** 31 - 1) return;
    const timer = window.setTimeout(expire, Math.max(ms, 0));
    return () => window.clearTimeout(timer);
  }, [session, expire]);

  const login = useCallback(
    async (body: LoginRequest) => {
      const auth = await authApi.login(body);
      save(toSession(auth));
      return auth.user;
    },
    [save],
  );

  const register = useCallback(
    async (body: RegisterRequest) => {
      const auth = await authApi.register(body);
      save(toSession(auth));
      return auth.user;
    },
    [save],
  );

  const logout = useCallback(() => {
    // En la misma transición que la navegación: si no, la guarda de la página protegida actual
    // redirigiría al login antes de llegar al catálogo.
    startTransition(() => {
      save(null);
      navigate('/', { replace: true });
    });
  }, [navigate, save]);

  const value = useMemo<AuthContextValue>(
    () => ({
      user: session?.user ?? null,
      isAuthenticated: Boolean(session),
      isAdmin: session?.user.role === 'ADMIN',
      sessionExpired,
      login,
      register,
      logout,
    }),
    [session, sessionExpired, login, register, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth debe usarse dentro de AuthProvider');
  return ctx;
}
