"use client";

import { useQueryClient } from "@tanstack/react-query";
import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from "react";
import { api, setSession, setSessionReplacedHandler, waitForSession, type Session } from "./api";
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
  const starts = useRef(0);

  /** Switches to this session, or to signed out, and forgets everything loaded for the previous user. */
  const start = useCallback(
    (session: Session | null) => {
      starts.current++;
      setSession(session);
      queryClient.clear();
      setState(session ? { status: "signedIn", user: session.user } : { status: "signedOut" });
    },
    [queryClient],
  );

  const restore = useCallback(() => {
    // Someone may sign in through the form while this is still waiting for the server. That session then wins.
    const before = starts.current;
    const overtaken = () => starts.current !== before;
    waitForSession(overtaken).then(
      (session) => {
        if (!overtaken()) start(session);
      },
      () => {
        if (!overtaken()) setState({ status: "unreachable" });
      },
    );
  }, [start]);

  useEffect(() => {
    setSessionReplacedHandler(start);
    restore();
  }, [start, restore]);

  const auth = useMemo<Auth>(() => {
    return {
      state,
      signIn: async (email, password) => start(await api.post<Session>("/api/auth/login", { email, password })),
      register: async (name, email, password) =>
        start(await api.post<Session>("/api/auth/register", { name, email, password })),
      signOut: async () => {
        await api.post("/api/auth/logout");
        start(null);
      },
      retry: () => {
        setState({ status: "loading" });
        restore();
      },
    };
  }, [state, start, restore]);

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
