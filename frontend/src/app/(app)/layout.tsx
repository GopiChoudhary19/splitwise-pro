"use client";

import { useMutation, useQuery } from "@tanstack/react-query";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useEffect } from "react";
import { Button, ErrorNote, Loading, WakingUp } from "@/components/ui";
import { api } from "@/lib/api";
import { useAuth, useMe } from "@/lib/auth";
import type { Inbox } from "@/lib/types";

const NAV = [
  { href: "/dashboard", label: "Overview" },
  { href: "/groups", label: "Groups" },
  { href: "/expenses", label: "Expenses" },
  { href: "/analytics", label: "Spending" },
  { href: "/notifications", label: "Alerts" },
];

export default function AppLayout({ children }: { children: React.ReactNode }) {
  const { state, retry } = useAuth();
  const router = useRouter();
  useEffect(() => {
    if (state.status === "signedOut") router.replace("/login");
  }, [state.status, router]);

  if (state.status === "unreachable") {
    return (
      <main className="mx-auto max-w-md px-4 py-20">
        <ErrorNote error={new Error("Can't reach the server.")} onRetry={retry} />
      </main>
    );
  }
  if (state.status !== "signedIn") {
    return (
      <main className="mx-auto max-w-md px-4 py-20">
        <Loading />
        <WakingUp />
      </main>
    );
  }
  // A different user gets fresh screens, with nothing left over from the previous one.
  return <Shell key={state.user.id}>{children}</Shell>;
}

function Shell({ children }: { children: React.ReactNode }) {
  const me = useMe();
  const { signOut } = useAuth();
  const leave = useMutation({ mutationFn: signOut });
  const pathname = usePathname();
  const inbox = useQuery({
    queryKey: ["notifications"],
    queryFn: () => api.get<Inbox>("/api/notifications"),
    refetchInterval: 30_000,
  });
  const unread = inbox.data?.unreadCount ?? 0;

  return (
    <div className="mx-auto max-w-6xl md:grid md:grid-cols-[13rem_minmax(0,1fr)] md:gap-8 md:px-6">
      <aside className="flex items-center justify-between gap-3 px-4 pt-4 md:sticky md:top-0 md:h-dvh md:flex-col md:items-stretch md:px-0 md:py-8">
        <p className="font-semibold text-accent md:px-3">SplitWise Pro</p>
        <nav
          aria-label="Main"
          className="fixed inset-x-0 bottom-0 z-10 flex border-t border-line bg-surface pb-[env(safe-area-inset-bottom)] md:static md:mt-6 md:flex-1 md:flex-col md:gap-1 md:border-0 md:bg-transparent"
        >
          {NAV.map(({ href, label }) => {
            const active = pathname === href || pathname.startsWith(`${href}/`);
            return (
              <Link
                key={href}
                href={href}
                aria-current={active ? "page" : undefined}
                className={`flex flex-1 items-center justify-center gap-1 py-3.5 text-xs font-medium md:flex-none md:justify-between md:rounded-lg md:px-3 md:py-2 md:text-sm ${active ? "text-accent md:bg-accent-soft" : "text-muted hover:text-ink"}`}
              >
                {label}
                {href === "/notifications" && unread > 0 && (
                  <span className="rounded-full bg-owe px-1.5 text-xs font-semibold text-surface tabular-nums">
                    {unread > 99 ? "99+" : unread}
                    <span className="sr-only"> unread</span>
                  </span>
                )}
              </Link>
            );
          })}
        </nav>
        <div className="flex min-w-0 items-center gap-2 md:flex-col md:items-stretch md:px-3">
          <p className="truncate text-sm font-medium">{me.name}</p>
          <p className="hidden truncate text-xs text-muted md:block">{me.email}</p>
          <Button variant="secondary" small disabled={leave.isPending} onClick={() => leave.mutate()}>
            Sign out
          </Button>
        </div>
      </aside>
      <main className="min-w-0 px-4 pt-6 pb-24 md:px-0 md:py-8">
        <ErrorNote error={leave.error} />
        {children}
      </main>
    </div>
  );
}
