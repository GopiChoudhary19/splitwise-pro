import type { Me } from "./types";

export class ApiError extends Error {
  constructor(
    readonly status: number,
    message: string,
    /** Messages for individual form fields, keyed by field name. */
    readonly fields: Record<string, string> = {},
  ) {
    super(message);
  }
}

export type Session = { accessToken: string; user: Me };

// Kept in memory only, never in localStorage, so injected scripts can't pick it up from storage. After a page load the
// httpOnly refresh cookie is exchanged for a new one.
let accessToken: string | null = null;
let userId: string | null = null;
let onSessionReplaced: (session: Session | null) => void = () => {};
let refreshing: Promise<Session | null> | null = null;

export function setSession(session: Session | null) {
  accessToken = session?.accessToken ?? null;
  userId = session?.user.id ?? null;
}

/** Called with null when the session has ended, or with a new session when another tab signed in as someone else. */
export function setSessionReplacedHandler(handler: (session: Session | null) => void) {
  onSessionReplaced = handler;
}

/** Resolves to null when there is no valid session. Simultaneous callers share one request. */
export function refreshSession(): Promise<Session | null> {
  refreshing ??= (async () => {
    try {
      return await send<Session>("POST", "/api/auth/refresh");
    } catch (error) {
      if (error instanceof ApiError && error.status === 401) return null;
      throw error;
    } finally {
      refreshing = null;
    }
  })();
  return refreshing;
}

// Free hosting stops an unused server, and starting it again takes a while.
const WAKE_UP_MS = 4 * 60_000;
const RETRY_MS = 3_000;

/** Like refreshSession, but keeps trying while the server is starting, until `stop` says it's no longer needed. */
export async function waitForSession(stop: () => boolean): Promise<Session | null> {
  const giveUpAt = Date.now() + WAKE_UP_MS;
  for (;;) {
    try {
      return await refreshSession();
    } catch (error) {
      if (stop() || Date.now() >= giveUpAt) throw error;
      await new Promise((resolve) => setTimeout(resolve, RETRY_MS));
    }
  }
}

async function send<T>(method: string, path: string, body?: unknown): Promise<T> {
  const isAuthCall = path.startsWith("/api/auth/");
  let response: Response;
  try {
    response = await fetch(path, {
      method,
      headers: {
        ...(body !== undefined && { "Content-Type": "application/json" }),
        ...(accessToken && !isAuthCall && { Authorization: `Bearer ${accessToken}` }),
      },
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch {
    throw new ApiError(0, "Can't reach the server. Check your connection and try again.");
  }
  if (!response.ok) {
    const problem = await response.json().catch(() => null);
    throw new ApiError(
      response.status,
      (response.status < 500 && problem?.detail) || "Something went wrong on our side. Try again in a moment.",
      problem?.errors,
    );
  }
  if (response.status === 204) return undefined as T;
  try {
    return (await response.json()) as T;
  } catch {
    // For example a host's "service is starting" page.
    throw new ApiError(0, "The server isn't ready yet. Try again in a moment.");
  }
}

async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  try {
    return await send<T>(method, path, body);
  } catch (error) {
    const expired = error instanceof ApiError && error.status === 401 && !path.startsWith("/api/auth/");
    if (!expired) throw error;
    const before = userId;
    const session = await refreshSession();
    if (session?.user.id !== before) {
      // The browser's tabs share one sign-in. Never repeat this user's request as somebody else.
      onSessionReplaced(session);
      throw error;
    }
    setSession(session);
    return send<T>(method, path, body);
  }
}

export const api = {
  get: <T>(path: string) => request<T>("GET", path),
  post: <T = void>(path: string, body?: unknown) => request<T>("POST", path, body),
  put: <T = void>(path: string, body?: unknown) => request<T>("PUT", path, body),
  delete: (path: string) => request<void>("DELETE", path),
};
