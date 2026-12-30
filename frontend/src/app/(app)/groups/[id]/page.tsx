"use client";

import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { useParams, useRouter } from "next/navigation";
import { useState } from "react";
import { ExpenseDialog } from "@/components/expense-dialog";
import { ExpenseList, Pager } from "@/components/expense-list";
import { GroupDialog, InviteDialog } from "@/components/group-forms";
import { MembersCard } from "@/components/members-card";
import { PaymentDialog } from "@/components/payment-dialog";
import { Button, Card, ConfirmDialog, Empty, ErrorNote, Loading, PageHeader } from "@/components/ui";
import { api } from "@/lib/api";
import { useMe } from "@/lib/auth";
import { formatMoney, formatTime } from "@/lib/format";
import type { Debt, Expense, GroupDetail, Page, Settlement } from "@/lib/types";
import { useChange } from "@/lib/use-change";

type OpenDialog =
  | { type: "expense"; expense?: Expense }
  | { type: "payment"; debt?: Debt }
  | { type: "invite" }
  | { type: "edit" }
  | null;

export default function GroupPage() {
  const { id } = useParams<{ id: string }>();
  const router = useRouter();
  const [dialog, setDialog] = useState<OpenDialog>(null);
  const [page, setPage] = useState(0);
  const close = () => setDialog(null);

  const group = useQuery({ queryKey: ["group", id], queryFn: () => api.get<GroupDetail>(`/api/groups/${id}`) });
  const expenses = useQuery({
    queryKey: ["expenses", "group", id, page],
    queryFn: () => api.get<Page<Expense>>(`/api/expenses?groupId=${id}&page=${page}`),
    placeholderData: keepPreviousData,
  });

  if (!group.data) {
    return group.error ? <ErrorNote error={group.error} onRetry={() => group.refetch()} /> : <Loading />;
  }
  const data = group.data;

  return (
    <>
      <PageHeader
        title={data.name}
        note={data.description || undefined}
        action={
          <div className="flex flex-wrap gap-2">
            {data.myRole === "ADMIN" && (
              <Button variant="quiet" onClick={() => setDialog({ type: "edit" })}>
                Edit group
              </Button>
            )}
            {data.members.length > 1 && (
              <Button variant="secondary" onClick={() => setDialog({ type: "payment" })}>
                Record payment
              </Button>
            )}
            <Button onClick={() => setDialog({ type: "expense" })}>Add expense</Button>
          </div>
        }
      />
      <div className="grid items-start gap-4 lg:grid-cols-[minmax(0,1fr)_22rem]">
        <div className="min-w-0 space-y-4">
          <DebtsCard group={data} onSettle={(debt) => setDialog({ type: "payment", debt })} />
          <Card title="Expenses">
            <ErrorNote error={expenses.error} onRetry={() => expenses.refetch()} />
            {expenses.isPending && <Loading />}
            {expenses.data?.totalItems === 0 && (
              <Empty>No expenses yet. Add the first one and everyone’s balance updates by itself.</Empty>
            )}
            {expenses.data && (
              <>
                <ExpenseList
                  expenses={expenses.data.items}
                  onEdit={(expense) => setDialog({ type: "expense", expense })}
                />
                <Pager page={expenses.data.page} totalPages={expenses.data.totalPages} onChange={setPage} />
              </>
            )}
          </Card>
        </div>
        <div className="min-w-0 space-y-4">
          <MembersCard
            group={data}
            onInvite={() => setDialog({ type: "invite" })}
            onLeft={() => router.replace("/groups")}
          />
          <PaymentsCard group={data} />
        </div>
      </div>

      {dialog?.type === "expense" && <ExpenseDialog group={data} expense={dialog.expense} onClose={close} />}
      {dialog?.type === "payment" && <PaymentDialog group={data} debt={dialog.debt} onClose={close} />}
      {dialog?.type === "invite" && <InviteDialog groupId={id} onClose={close} />}
      {dialog?.type === "edit" && <GroupDialog group={data} onClose={close} onSaved={close} />}
    </>
  );
}

function DebtsCard({ group, onSettle }: { group: GroupDetail; onSettle: (debt: Debt) => void }) {
  const me = useMe();
  const [reminded, setReminded] = useState<string | null>(null);
  const remind = useChange(async (person: Debt["from"]) => {
    await api.post(`/api/groups/${group.id}/reminders`, { userId: person.id });
    setReminded(person.name);
  });
  const settle = (debt: Debt) => {
    remind.reset();
    onSettle(debt);
  };

  return (
    <Card title="Who owes whom">
      {group.debts.length === 0 ? (
        <Empty>Everyone is settled up.</Empty>
      ) : (
        <ul className="divide-y divide-line">
          {group.debts.map((debt) => (
            <li
              key={`${debt.from.id}-${debt.to.id}`}
              className="flex flex-wrap items-center justify-between gap-x-4 gap-y-2 py-3"
            >
              <p className="min-w-0 text-sm wrap-anywhere">
                <span className="font-medium">{debt.from.id === me.id ? "You" : debt.from.name}</span>{" "}
                {debt.from.id === me.id ? "owe" : "owes"}{" "}
                <span className="font-medium">{debt.to.id === me.id ? "you" : debt.to.name}</span>{" "}
                <span className="font-semibold tabular-nums">{formatMoney(debt.amount, group.currency)}</span>
              </p>
              {debt.from.id === me.id && (
                <Button small onClick={() => settle(debt)}>
                  Settle up
                </Button>
              )}
              {debt.to.id === me.id && (
                <span className="flex gap-2">
                  <Button small variant="quiet" disabled={remind.isPending} onClick={() => remind.mutate(debt.from)}>
                    Remind
                  </Button>
                  <Button small variant="secondary" onClick={() => settle(debt)}>
                    Mark as paid
                  </Button>
                </span>
              )}
            </li>
          ))}
        </ul>
      )}
      {remind.isSuccess && (
        <p role="status" className="mt-2 text-sm text-gain">
          Reminder sent to {reminded}.
        </p>
      )}
      <ErrorNote error={remind.error} />
    </Card>
  );
}

function PaymentsCard({ group }: { group: GroupDetail }) {
  const me = useMe();
  const [deleting, setDeleting] = useState<Settlement | null>(null);
  const path = `/api/groups/${group.id}/settlements`;
  const payments = useQuery({ queryKey: ["settlements", group.id], queryFn: () => api.get<Settlement[]>(path) });
  const remove = useChange(
    (payment: Settlement) => api.delete(`${path}/${payment.id}`),
    () => setDeleting(null),
  );
  const nameOf = (person: { id: string; name: string }) => (person.id === me.id ? "You" : person.name);

  return (
    <Card title="Payments">
      <ErrorNote error={payments.error} onRetry={() => payments.refetch()} />
      {payments.isPending && <Loading />}
      {payments.data?.length === 0 && <Empty>Recorded payments will be listed here.</Empty>}
      <ul className="divide-y divide-line">
        {payments.data?.map((payment) => (
          <li key={payment.id} className="flex items-start justify-between gap-3 py-3 text-sm">
            <div className="min-w-0">
              <p className="wrap-anywhere">
                {nameOf(payment.from)} paid {payment.to.id === me.id ? "you" : payment.to.name}{" "}
                <span className="font-semibold tabular-nums">{formatMoney(payment.amount, group.currency)}</span>
              </p>
              <p className="wrap-anywhere text-muted">
                {formatTime(payment.createdAt)}
                {payment.note && ` · ${payment.note}`}
              </p>
            </div>
            {payment.deletable && (
              <Button
                small
                variant="quiet"
                aria-label={`Delete payment of ${formatMoney(payment.amount, group.currency)}`}
                onClick={() => {
                  remove.reset();
                  setDeleting(payment);
                }}
              >
                Delete
              </Button>
            )}
          </li>
        ))}
      </ul>
      {deleting && (
        <ConfirmDialog
          title="Delete this payment?"
          confirmLabel="Delete payment"
          pending={remove.isPending}
          error={remove.error}
          onConfirm={() => remove.mutate(deleting)}
          onClose={() => setDeleting(null)}
        >
          The {formatMoney(deleting.amount, group.currency)} will count as unpaid again. This can’t be undone.
        </ConfirmDialog>
      )}
    </Card>
  );
}
