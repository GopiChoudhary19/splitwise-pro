"use client";

import { useEffect, useId, useRef, useState } from "react";
import { ApiError } from "@/lib/api";
import { formatMoney } from "@/lib/format";

const BUTTON_STYLES = {
  primary: "bg-accent text-accent-ink hover:opacity-90",
  secondary: "border border-line bg-surface hover:bg-accent-soft",
  danger: "border border-line bg-surface text-owe hover:bg-owe-soft",
  quiet: "text-muted hover:text-ink hover:bg-accent-soft",
};

export function Button({
  variant = "primary",
  small,
  className = "",
  type = "button",
  ...props
}: React.ComponentProps<"button"> & { variant?: keyof typeof BUTTON_STYLES; small?: boolean }) {
  return (
    <button
      type={type}
      className={`inline-flex cursor-pointer items-center justify-center rounded-lg font-medium whitespace-nowrap transition disabled:cursor-not-allowed disabled:opacity-50 ${small ? "h-8 px-3 text-sm" : "h-10 px-4 text-sm"} ${BUTTON_STYLES[variant]} ${className}`}
      {...props}
    />
  );
}

const CONTROL =
  "h-10 w-full rounded-lg border border-line bg-surface px-3 text-sm placeholder:text-muted/70 aria-invalid:border-owe";

type FieldProps = { label: string; error?: string; hint?: string };

function FieldShell({ label, error, hint, id, children }: FieldProps & { id: string; children: React.ReactNode }) {
  return (
    <div className="min-w-0">
      <label htmlFor={id} className="mb-1 block text-sm font-medium">
        {label}
      </label>
      {children}
      {(error || hint) && (
        <p id={`${id}-note`} className={`mt-1 text-sm ${error ? "text-owe" : "text-muted"}`}>
          {error ?? hint}
        </p>
      )}
    </div>
  );
}

export function Input({ label, error, hint, className = "", ...props }: FieldProps & React.ComponentProps<"input">) {
  const id = useId();
  return (
    <FieldShell {...{ label, error, hint, id }}>
      <input
        id={id}
        aria-invalid={!!error}
        aria-describedby={error || hint ? `${id}-note` : undefined}
        className={`${CONTROL} ${className}`}
        {...props}
      />
    </FieldShell>
  );
}

export function Select({ label, error, hint, children, ...props }: FieldProps & React.ComponentProps<"select">) {
  const id = useId();
  return (
    <FieldShell {...{ label, error, hint, id }}>
      <select
        id={id}
        aria-invalid={!!error}
        aria-describedby={error || hint ? `${id}-note` : undefined}
        className={CONTROL}
        {...props}
      >
        {children}
      </select>
    </FieldShell>
  );
}

export function Card({
  title,
  action,
  children,
  className = "",
}: {
  title?: string;
  action?: React.ReactNode;
  children: React.ReactNode;
  className?: string;
}) {
  return (
    <section className={`min-w-0 rounded-xl border border-line bg-surface p-5 ${className}`}>
      {(title || action) && (
        <div className="mb-4 flex min-h-8 items-center justify-between gap-3">
          {title && <h2 className="font-semibold">{title}</h2>}
          {action}
        </div>
      )}
      {children}
    </section>
  );
}

export function PageHeader({ title, note, action }: { title: string; note?: string; action?: React.ReactNode }) {
  return (
    <header className="mb-6 flex flex-wrap items-end justify-between gap-x-6 gap-y-3">
      <div className="min-w-0">
        <h1 className="text-2xl font-semibold tracking-tight wrap-anywhere">{title}</h1>
        {note && <p className="mt-1 text-sm text-muted wrap-anywhere">{note}</p>}
      </div>
      {action}
    </header>
  );
}

/** A balance in words as well as color: "you get back" or "you owe". */
export function Balance({ amount, currency }: { amount: number; currency: string }) {
  if (amount === 0) return <span className="text-sm text-muted">Settled up</span>;
  const owed = amount > 0;
  return (
    <span className="text-right">
      <span className="block text-xs text-muted">{owed ? "You get back" : "You owe"}</span>
      <span className={`font-semibold tabular-nums ${owed ? "text-gain" : "text-owe"}`}>
        {formatMoney(Math.abs(amount), currency)}
      </span>
    </span>
  );
}

export function Avatar({ name }: { name: string }) {
  const initials = name
    .split(/\s+/)
    .slice(0, 2)
    .map((word) => [...word][0])
    .join("")
    .toUpperCase();
  return (
    <span
      aria-hidden
      className="inline-flex size-9 shrink-0 items-center justify-center rounded-full bg-accent-soft text-xs font-semibold text-accent"
    >
      {initials}
    </span>
  );
}

export function Empty({ children, action }: { children: React.ReactNode; action?: React.ReactNode }) {
  return (
    <div className="flex flex-col items-start gap-3 py-2 text-sm text-muted">
      <p>{children}</p>
      {action}
    </div>
  );
}

export function Loading() {
  return (
    <div role="status" aria-label="Loading" className="space-y-3">
      <div className="h-5 w-2/3 animate-pulse rounded bg-line" />
      <div className="h-5 w-full animate-pulse rounded bg-line" />
      <div className="h-5 w-1/2 animate-pulse rounded bg-line" />
    </div>
  );
}

/** Explains a long wait for the server, once it has lasted a few seconds. */
export function WakingUp() {
  const [slow, setSlow] = useState(false);
  useEffect(() => {
    const timer = setTimeout(() => setSlow(true), 4_000);
    return () => clearTimeout(timer);
  }, []);
  return (
    <p role="status" className="mt-6 text-sm text-muted">
      {slow && "The server is waking up. This can take a few minutes."}
    </p>
  );
}

export function ErrorNote({ error, onRetry }: { error: unknown; onRetry?: () => void }) {
  if (!error) return null;
  return (
    <div role="alert" className="flex items-center justify-between gap-3 rounded-lg bg-owe-soft px-3 py-2 text-sm text-owe">
      <span>{error instanceof Error ? error.message : "Something went wrong."}</span>
      {onRetry && (
        <Button variant="secondary" small onClick={onRetry}>
          Try again
        </Button>
      )}
    </div>
  );
}

/** Field messages from a rejected request, if there are any. */
export function fieldErrors(error: unknown): Record<string, string> {
  return error instanceof ApiError ? error.fields : {};
}

/** Mount it to open it. Escape, the close button and the backdrop all call onClose. */
export function Dialog({
  title,
  onClose,
  children,
}: {
  title: string;
  onClose: () => void;
  children: React.ReactNode;
}) {
  const ref = useRef<HTMLDialogElement>(null);
  const titleId = useId();
  useEffect(() => {
    const dialog = ref.current;
    dialog?.showModal();
    // The browser would pick the close button; the first field is where people want to start.
    dialog?.querySelector<HTMLElement>("form input, form select")?.focus();
    return () => dialog?.close();
  }, []);
  return (
    <dialog
      ref={ref}
      aria-labelledby={titleId}
      onCancel={(event) => {
        event.preventDefault();
        onClose();
      }}
      onMouseDown={(event) => event.target === event.currentTarget && onClose()}
      className="m-auto w-[min(32rem,calc(100vw-2rem))] rounded-xl border border-line bg-surface p-0 text-ink"
    >
      <div className="p-5">
        <div className="mb-4 flex items-center justify-between gap-3">
          <h2 id={titleId} className="text-lg font-semibold">
            {title}
          </h2>
          <Button variant="quiet" small onClick={onClose} aria-label="Close">
            ✕
          </Button>
        </div>
        {children}
      </div>
    </dialog>
  );
}

/** Asks before doing something that can't be undone. */
export function ConfirmDialog({
  title,
  children,
  confirmLabel,
  pending,
  error,
  onConfirm,
  onClose,
}: {
  title: string;
  children: React.ReactNode;
  confirmLabel: string;
  pending: boolean;
  error: unknown;
  onConfirm: () => void;
  onClose: () => void;
}) {
  return (
    <Dialog title={title} onClose={onClose}>
      <div className="space-y-4">
        <p className="text-sm text-muted">{children}</p>
        <ErrorNote error={error} />
        <div className="flex justify-end gap-2">
          <Button variant="secondary" onClick={onClose}>
            Keep it
          </Button>
          <Button variant="danger" onClick={onConfirm} disabled={pending}>
            {confirmLabel}
          </Button>
        </div>
      </div>
    </Dialog>
  );
}
