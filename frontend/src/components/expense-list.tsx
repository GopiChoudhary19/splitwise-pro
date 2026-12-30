"use client";

import { useState } from "react";
import { Button, ConfirmDialog } from "@/components/ui";
import { api } from "@/lib/api";
import { useMe } from "@/lib/auth";
import { formatDate, formatMoney } from "@/lib/format";
import { CATEGORIES, type Expense } from "@/lib/types";
import { useChange } from "@/lib/use-change";

export function ExpenseList({
  expenses,
  showGroup,
  onEdit,
}: {
  expenses: Expense[];
  showGroup?: boolean;
  onEdit?: (expense: Expense) => void;
}) {
  const [deleting, setDeleting] = useState<Expense | null>(null);
  const remove = useChange(
    (expense: Expense) => api.delete(`/api/groups/${expense.groupId}/expenses/${expense.id}`),
    () => setDeleting(null),
  );
  return (
    <>
      <ul className="divide-y divide-line">
        {expenses.map((expense) => (
          <ExpenseRow
            key={expense.id}
            expense={expense}
            showGroup={showGroup}
            onEdit={onEdit}
            onDelete={() => {
              remove.reset();
              setDeleting(expense);
            }}
          />
        ))}
      </ul>
      {deleting && (
        <ConfirmDialog
          title="Delete this expense?"
          confirmLabel="Delete expense"
          pending={remove.isPending}
          error={remove.error}
          onConfirm={() => remove.mutate(deleting)}
          onClose={() => setDeleting(null)}
        >
          “{deleting.description}” ({formatMoney(deleting.amount, deleting.currency)}) will be removed and everyone’s
          balance recalculated. This can’t be undone.
        </ConfirmDialog>
      )}
    </>
  );
}

function ExpenseRow({
  expense,
  showGroup,
  onEdit,
  onDelete,
}: {
  expense: Expense;
  showGroup?: boolean;
  onEdit?: (expense: Expense) => void;
  onDelete: () => void;
}) {
  const me = useMe();
  const nameOf = (person: { id: string; name: string }) => (person.id === me.id ? "You" : person.name);
  const myShare = expense.splits.find((split) => split.user.id === me.id)?.amount;
  const money = (amount: number) => formatMoney(amount, expense.currency);

  return (
    <li>
      <details className="group">
        <summary className="flex cursor-pointer list-none items-center justify-between gap-4 rounded-lg py-3 [&::-webkit-details-marker]:hidden">
          <span className="min-w-0">
            <span className="block truncate font-medium group-open:whitespace-normal">{expense.description}</span>
            <span className="block text-sm text-muted">
              {formatDate(expense.date)} · {CATEGORIES[expense.category]}
              {showGroup && ` · ${expense.groupName}`}
            </span>
          </span>
          <span className="shrink-0 text-right tabular-nums">
            <span className="block font-semibold">{money(expense.amount)}</span>
            <span className="block text-sm text-muted">
              {myShare === undefined ? "Not included" : `Your share ${money(myShare)}`}
            </span>
          </span>
        </summary>
        <div className="mb-3 rounded-lg bg-page p-4 text-sm">
          <p className="mb-2">
            {nameOf(expense.paidBy)} paid {money(expense.amount)}, split{" "}
            {expense.splitType === "EQUAL" ? "equally" : "by custom amounts"}.
          </p>
          <ul className="space-y-1">
            {expense.splits.map((split) => (
              <li key={split.user.id} className="flex justify-between gap-4 text-muted">
                <span className="truncate">{nameOf(split.user)}</span>
                <span className="tabular-nums">{money(split.amount)}</span>
              </li>
            ))}
          </ul>
          {expense.editable && (
            <div className="mt-3 flex gap-2">
              {onEdit && (
                <Button small variant="secondary" onClick={() => onEdit(expense)}>
                  Edit
                </Button>
              )}
              <Button small variant="danger" onClick={onDelete}>
                Delete
              </Button>
            </div>
          )}
        </div>
      </details>
    </li>
  );
}

export function Pager({
  page,
  totalPages,
  onChange,
}: {
  page: number;
  totalPages: number;
  onChange: (page: number) => void;
}) {
  if (totalPages <= 1) return null;
  return (
    <div className="mt-4 flex items-center justify-between gap-3">
      <Button small variant="secondary" disabled={page === 0} onClick={() => onChange(page - 1)}>
        Newer
      </Button>
      <span className="text-sm text-muted tabular-nums">
        Page {page + 1} of {totalPages}
      </span>
      <Button small variant="secondary" disabled={page + 1 >= totalPages} onClick={() => onChange(page + 1)}>
        Older
      </Button>
    </div>
  );
}
