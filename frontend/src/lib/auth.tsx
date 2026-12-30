"use client";

import { useQueryClient } from "@tanstack/react-query";
import { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";
import { api, refreshSession, setAccessToken, setSessionLostHandler, type Session } from "./api";
import type { Me } from "./types";

type AuthState =
  | { status: "loading" }
  | { status: "unreachable" }
  | { status: "signedOut" }
  | { status: "signedIn"; user: Me };

type Auth = {
  state: AuthState;
  signIn: (email: string, password: string) => Promise<void>;
  register: (name: string, email: string, password: string) => Promise<void>;
  signOut: () => Promise<void>;
  retry: () => void;
};

const AuthContext = createContext<Auth | null>(null);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const queryClient = useQueryClient();
  const [state, setState] = useState<AuthState>({ status: "loading" });

  const restore = useCallback(() => {
    refreshSession().then(
      (session) => setState(session ? { status: "signedIn", user: session.user } : { status: "signedOut" }),
      () => setState({ status: "unreachable" }),
    );
  }, []);

  const clear = useCallback(() => {
    setAccessToken(null);
    queryClient.clear();
    setState({ status: "signedOut" });
  }, [queryClient]);

  useEffect(() => {
    setSessionLostHandler(clear);
    restore();
  }, [clear, restore]);

  const auth = useMemo<Auth>(() => {
    const start = (session: Session) => {
      setAccessToken(session.accessToken);
      queryClient.clear();
      setState({ status: "signedIn", user: session.user });
    };
    return {
      state,
      signIn: async (email, password) => start(await api.post<Session>("/api/auth/login", { email, password })),
      register: async (name, email, password) =>
        start(await api.post<Session>("/api/auth/register", { name, email, password })),
      signOut: async () => {
        await api.post("/api/auth/logout");
        clear();
      },
      retry: () => {
        setState({ status: "loading" });
        restore();
      },
    };
  }, [state, queryClient, clear, restore]);

  return <AuthContext value={auth}>{children}</AuthContext>;
}

export function useAuth() {
  const auth = useContext(AuthContext);
  if (!auth) throw new Error("useAuth must be used inside AuthProvider");
  return auth;
}

/** The signed-in user. Only for components inside the signed-in part of the app. */
export function useMe(): Me {
  const { state } = useAuth();
  if (state.status !== "signedIn") throw new Error("useMe needs a signed-in user");
  return state.user;
}
