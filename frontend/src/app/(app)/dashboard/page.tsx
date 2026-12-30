"use client";

import { useQuery } from "@tanstack/react-query";
import Link from "next/link";
import { ExpenseList } from "@/components/expense-list";
import { InviteBanner } from "@/components/group-forms";
import { Balance, Card, Empty, ErrorNote, Loading, PageHeader } from "@/components/ui";
import { api } from "@/lib/api";
import { useMe } from "@/lib/auth";
import { formatMoney } from "@/lib/format";
import type { Expense, GroupListItem, Page, ReceivedInvite } from "@/lib/types";

/** What the user is owed and owes in total, kept apart per currency. */
function totalsByCurrency(groups: GroupListItem[]) {
  const totals = new Map<string, { currency: string; owed: number; owe: number }>();
  for (const { currency, myBalance } of groups) {
    const total = totals.get(currency) ?? { currency, owed: 0, owe: 0 };
    if (myBalance > 0) total.owed += myBalance;
    else total.owe -= myBalance;
    totals.set(currency, total);
  }
  return [...totals.values()];
}

export default function DashboardPage() {
  const me = useMe();
  const groups = useQuery({ queryKey: ["groups"], queryFn: () => api.get<GroupListItem[]>("/api/groups") });
  const invites = useQuery({ queryKey: ["invites"], queryFn: () => api.get<ReceivedInvite[]>("/api/invites") });
  const expenses = useQuery({
    queryKey: ["expenses", "recent"],
    queryFn: () => api.get<Page<Expense>>("/api/expenses"),
  });

  return (
    <>
      <PageHeader title={`Hello, ${me.name}`} note="Where you stand across all your groups." />
      {invites.data?.map((invite) => <InviteBanner key={invite.id} invite={invite} />)}
      <ErrorNote error={groups.error} onRetry={() => groups.refetch()} />
      {totalsByCurrency(groups.data ?? []).map(({ currency, owed, owe }) => (
        <div
          key={currency}
          className="mb-4 grid grid-cols-2 divide-x divide-line rounded-xl border border-line bg-surface"
        >
          <div className="min-w-0 p-5">
            <p className="text-sm text-muted">You get back</p>
            <p
              className={`mt-1 text-xl font-semibold tracking-tight wrap-anywhere sm:text-3xl ${owed ? "text-gain" : "text-muted"}`}
            >
              {formatMoney(owed, currency)}
            </p>
          </div>
          <div className="min-w-0 p-5">
            <p className="text-sm text-muted">You owe</p>
            <p
              className={`mt-1 text-xl font-semibold tracking-tight wrap-anywhere sm:text-3xl ${owe ? "text-owe" : "text-muted"}`}
            >
              {formatMoney(owe, currency)}
            </p>
          </div>
        </div>
      ))}
      <div className="grid items-start gap-4 lg:grid-cols-2">
        <Card
          title="Groups"
          action={
            <Link href="/groups" className="text-sm font-medium text-accent">
              All groups
            </Link>
          }
        >
          {groups.isPending ? <Loading /> : <GroupRows groups={(groups.data ?? []).slice(0, 5)} />}
        </Card>
        <Card
          title="Recent expenses"
          action={
            <Link href="/expenses" className="text-sm font-medium text-accent">
              Full history
            </Link>
          }
        >
          <ErrorNote error={expenses.error} onRetry={() => expenses.refetch()} />
          {expenses.isPending ? (
            <Loading />
          ) : expenses.data?.items.length ? (
            <ExpenseList expenses={expenses.data.items.slice(0, 5)} showGroup />
          ) : (
            <Empty>Expenses from your groups will show up here.</Empty>
          )}
        </Card>
      </div>
    </>
  );
}

function GroupRows({ groups }: { groups: GroupListItem[] }) {
  if (groups.length === 0) {
    return (
      <Empty
        action={
          <Link href="/groups" className="font-medium text-accent">
            Create your first group
          </Link>
        }
      >
        Start a group for a trip, a flat or a regular lunch crowd.
      </Empty>
    );
  }
  return (
    <ul className="divide-y divide-line">
      {groups.map((group) => (
        <li key={group.id}>
          <Link href={`/groups/${group.id}`} className="flex min-h-16 items-center justify-between gap-4 py-2">
            <span className="min-w-0">
              <span className="block truncate font-medium">{group.name}</span>
              <span className="text-sm text-muted">
                {group.memberCount} {group.memberCount === 1 ? "member" : "members"}
              </span>
            </span>
            <Balance amount={group.myBalance} currency={group.currency} />
          </Link>
        </li>
      ))}
    </ul>
  );
}
