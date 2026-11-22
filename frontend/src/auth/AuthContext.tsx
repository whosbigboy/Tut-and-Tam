import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from "react";
import { sessionStore } from "../api/client";
import type { LoginResponse, Role, Session } from "../types";

interface AuthValue {
  session: Session | null;
  isAuthenticated: boolean;
  role: Role | null;
  login: (response: LoginResponse) => Session;
  logout: () => void;
}

const AuthContext = createContext<AuthValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [session, setSession] = useState<Session | null>(() => sessionStore.read());

  useEffect(() => {
    const onExpired = () => setSession(null);
    window.addEventListener("auth:expired", onExpired);
    return () => window.removeEventListener("auth:expired", onExpired);
  }, []);

  const login = useCallback((response: LoginResponse) => {
    if (!response.authenticated || !response.token || !response.role) {
      throw new Error("Неверный ответ авторизации");
    }
    const next: Session = {
      token: response.token,
      role: response.role,
      userId: response.userId ?? "",
      fio: response.fio ?? "",
    };
    sessionStore.write(next);
    setSession(next);
    return next;
  }, []);

  const logout = useCallback(() => {
    sessionStore.clear();
    setSession(null);
  }, []);

  const value = useMemo<AuthValue>(
    () => ({
      session,
      isAuthenticated: Boolean(session),
      role: session?.role ?? null,
      login,
      logout,
    }),
    [session, login, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthValue {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error("useAuth must be used inside AuthProvider");
  }
  return context;
}

export function homePath(role: Role | null): string {
  return role === "MANAGER" ? "/" : "/my";
}
