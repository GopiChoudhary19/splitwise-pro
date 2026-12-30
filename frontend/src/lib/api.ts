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
let onSessionLost: () => void = () => {};
let refreshing: Promise<Session | null> | null = null;

export function setAccessToken(token: string | null) {
  accessToken = token;
}

export function setSessionLostHandler(handler: () => void) {
  onSessionLost = handler;
}

/** Resolves to null when there is no valid session. Simultaneous callers share one request. */
export function refreshSession(): Promise<Session | null> {
  refreshing ??= (async () => {
    try {
      const session = await send<Session>("POST", "/api/auth/refresh");
      accessToken = session.accessToken;
      return session;
    } catch (error) {
      if (error instanceof ApiError && error.status === 401) return null;
      throw error;
    } finally {
      refreshing = null;
    }
  })();
  return refreshing;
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
  return (response.status === 204 ? undefined : await response.json()) as T;
}

async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  try {
    return await send<T>(method, path, body);
  } catch (error) {
    const expired = error instanceof ApiError && error.status === 401 && !path.startsWith("/api/auth/");
    if (!expired) throw error;
    if (!(await refreshSession())) {
      onSessionLost();
      throw error;
    }
    return send<T>(method, path, body);
  }
}

export const api = {
  get: <T>(path: string) => request<T>("GET", path),
  post: <T = void>(path: string, body?: unknown) => request<T>("POST", path, body),
  put: <T = void>(path: string, body?: unknown) => request<T>("PUT", path, body),
  delete: (path: string) => request<void>("DELETE", path),
};
