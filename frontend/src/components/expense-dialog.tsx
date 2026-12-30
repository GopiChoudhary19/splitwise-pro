"use client";

import { useState } from "react";
import { Button, Dialog, ErrorNote, Input, Select, fieldErrors } from "@/components/ui";
import { api } from "@/lib/api";
import { useMe } from "@/lib/auth";
import { formatMoney, parseCents, today } from "@/lib/format";
import { CATEGORIES, type Expense, type GroupDetail, type SplitType } from "@/lib/types";
import { useChange } from "@/lib/use-change";

/** Adds an expense to the group, or edits the given one. */
export function ExpenseDialog({
  group,
  expense,
  onClose,
}: {
  group: GroupDetail;
  expense?: Expense;
  onClose: () => void;
}) {
  const me = useMe();
  const [description, setDescription] = useState(expense?.description ?? "");
  const [amount, setAmount] = useState(expense ? expense.amount.toFixed(2) : "");
  const [category, setCategory] = useState<string>(expense?.category ?? "FOOD");
  const [date, setDate] = useState(expense?.date ?? today());
  const [paidBy, setPaidBy] = useState(expense?.paidBy.id ?? me.id);
  const [splitType, setSplitType] = useState<SplitType>(expense?.splitType ?? "EQUAL");
  const [included, setIncluded] = useState(
    () => new Set(expense ? expense.splits.map((s) => s.user.id) : group.members.map((m) => m.id)),
  );
  const [shares, setShares] = useState<Record<string, string>>(() =>
    Object.fromEntries((expense?.splits ?? []).map((s) => [s.user.id, s.amount.toFixed(2)])),
  );

  const totalCents = parseCents(amount);
  const participants = group.members.filter((member) => included.has(member.id));
  // An empty box counts as nothing yet; anything unreadable makes the split invalid.
  const shareCents = participants.map((member) => (shares[member.id]?.trim() ? parseCents(shares[member.id]) : 0));
  const sharesValid = shareCents.every((cents) => cents !== null);
  const remaining = (totalCents ?? 0) - shareCents.reduce<number>((sum, cents) => sum + (cents ?? 0), 0);
  const money = (cents: number) => formatMoney(cents / 100, group.currency);

  let problem: string | null = null;
  if (participants.length === 0) problem = "Include at least one person.";
  else if (splitType === "EXACT" && !sharesValid) problem = "Enter each share as a number, like 250 or 99.50.";
  else if (splitType === "EXACT" && totalCents !== null && remaining !== 0)
    problem = remaining > 0 ? `${money(remaining)} left to assign.` : `${money(-remaining)} too much assigned.`;

  const save = useChange(() => {
    const body = {
      description,
      category,
      amount: Number(amount),
      paidBy,
      splitType,
      date,
      splits: participants.map((member, index) => ({
        userId: member.id,
        ...(splitType === "EXACT" && { amount: (shareCents[index] ?? 0) / 100 }),
      })),
    };
    const path = `/api/groups/${group.id}/expenses`;
    return expense ? api.put(`${path}/${expense.id}`, body) : api.post(path, body);
  }, onClose);
  const errors = fieldErrors(save.error);
  const amountError =
    errors.amount ?? (amount && !totalCents ? "Enter an amount above zero, like 250 or 99.50." : undefined);

  function toggle(id: string) {
    const next = new Set(included);
    if (!next.delete(id)) next.add(id);
    setIncluded(next);
  }

  return (
    <Dialog title={expense ? "Edit expense" : "Add expense"} onClose={onClose}>
      <form
        className="space-y-4"
        onSubmit={(event) => {
          event.preventDefault();
          if (totalCents && !problem) save.mutate();
        }}
      >
        <Input
          label="What was it for?"
          placeholder="Dinner"
          required
          maxLength={120}
          value={description}
          onChange={(e) => setDescription(e.target.value)}
          error={errors.description}
        />
        <div className="grid grid-cols-2 gap-4">
          <Input
            label={`Amount (${group.currency})`}
            inputMode="decimal"
            required
            value={amount}
            onChange={(e) => setAmount(e.target.value)}
            error={amountError}
          />
          <Input
            label="Date"
            type="date"
            required
            max={today()}
            value={date}
            onChange={(e) => setDate(e.target.value)}
            error={errors.date}
          />
          <Select label="Paid by" value={paidBy} onChange={(e) => setPaidBy(e.target.value)}>
            {group.members.map((member) => (
              <option key={member.id} value={member.id}>
                {member.id === me.id ? "You" : member.name}
              </option>
            ))}
          </Select>
          <Select label="Category" value={category} onChange={(e) => setCategory(e.target.value)}>
            {Object.entries(CATEGORIES).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </Select>
        </div>

        <fieldset>
          <legend className="mb-2 text-sm font-medium">Split between</legend>
          <div className="mb-3 grid grid-cols-2 gap-1 rounded-lg border border-line p-1">
            {(["EQUAL", "EXACT"] as const).map((type) => (
              <button
                key={type}
                type="button"
                aria-pressed={splitType === type}
                onClick={() => setSplitType(type)}
                className={`h-8 cursor-pointer rounded-md text-sm font-medium ${splitType === type ? "bg-accent text-accent-ink" : "text-muted hover:text-ink"}`}
              >
                {type === "EQUAL" ? "Equally" : "Custom amounts"}
              </button>
            ))}
          </div>
          <ul className="divide-y divide-line">
            {group.members.map((member) => (
              <li key={member.id} className="flex min-h-12 items-center justify-between gap-3 py-1">
                <label className="flex min-w-0 flex-1 cursor-pointer items-center gap-3 text-sm">
                  <input
                    type="checkbox"
                    className="size-4 accent-(--accent)"
                    checked={included.has(member.id)}
                    onChange={() => toggle(member.id)}
                  />
                  <span className="truncate">{member.id === me.id ? "You" : member.name}</span>
                </label>
                {included.has(member.id) && splitType === "EXACT" && (
                  <input
                    aria-label={`Share for ${member.name}`}
                    inputMode="decimal"
                    placeholder="0.00"
                    value={shares[member.id] ?? ""}
                    onChange={(e) => setShares({ ...shares, [member.id]: e.target.value })}
                    className="h-9 w-28 rounded-lg border border-line bg-surface px-3 text-right text-sm tabular-nums"
                  />
                )}
              </li>
            ))}
          </ul>
          <p aria-live="polite" className={`mt-2 text-sm ${problem ? "text-owe" : "text-muted"}`}>
            {problem ??
              (splitType === "EXACT"
                ? "Everything is assigned."
                : totalCents
                  ? `${money(Math.floor(totalCents / participants.length))} each${totalCents % participants.length ? ", with the leftover cents spread out" : ""}.`
                  : "Everyone ticked pays the same.")}
          </p>
        </fieldset>

        <ErrorNote error={save.error} />
        <div className="flex justify-end">
          <Button type="submit" disabled={save.isPending || !totalCents || !!problem}>
            {expense ? "Save changes" : "Add expense"}
          </Button>
        </div>
      </form>
    </Dialog>
  );
}
