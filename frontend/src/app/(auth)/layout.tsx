"use client";

import { useRouter } from "next/navigation";
import { useEffect } from "react";
import { WakingUp } from "@/components/ui";
import { useAuth } from "@/lib/auth";

export default function AuthLayout({ children }: { children: React.ReactNode }) {
  const { state } = useAuth();
  const router = useRouter();
  useEffect(() => {
    if (state.status === "signedIn") router.replace("/dashboard");
  }, [state.status, router]);

  return (
    <main className="mx-auto flex min-h-dvh max-w-sm flex-col justify-center px-4 py-10">
      <p className="mb-6 text-sm font-semibold text-accent">SplitWise Pro</p>
      {children}
      {state.status === "loading" && <WakingUp />}
    </main>
  );
}
