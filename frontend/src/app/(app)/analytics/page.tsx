"use client";

import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { BarList } from "@/components/bar-list";
import { MonthlyChart } from "@/components/monthly-chart";
import { Button, Card, Empty, ErrorNote, Loading, PageHeader } from "@/components/ui";
import { api } from "@/lib/api";
import { formatMoney, formatMonth, shiftMonth, today } from "@/lib/format";
import { CATEGORIES, type SpendingReport } from "@/lib/types";

export default function AnalyticsPage() {
  const [thisMonth] = useState(() => today().slice(0, 7));
  const [month, setMonth] = useState(thisMonth);
  const [currency, setCurrency] = useState("");
  const report = useQuery({
    queryKey: ["analytics", month, currency],
    queryFn: () =>
      api.get<SpendingReport>(`/api/analytics?month=${month}${currency ? `&currency=${currency}` : ""}`),
    placeholderData: keepPreviousData,
  });

  return (
    <>
      <PageHeader title="Spending" note="Your own share of every expense, not what the whole group spent." />
      <div className="mb-4 flex flex-wrap items-center gap-2">
        <Button small variant="secondary" aria-label="Previous month" onClick={() => setMonth(shiftMonth(month, -1))}>
          ←
        </Button>
        <p aria-live="polite" className="min-w-36 text-center font-medium">
          {formatMonth(month)}
        </p>
        <Button
          small
          variant="secondary"
          aria-label="Next month"
          disabled={month >= thisMonth}
          onClick={() => setMonth(shiftMonth(month, 1))}
        >
          →
        </Button>
        {(report.data?.currencies.length ?? 0) > 1 && (
          <select
            aria-label="Currency"
            value={report.data?.currency}
            onChange={(e) => setCurrency(e.target.value)}
            className="ml-auto h-8 rounded-lg border border-line bg-surface px-2 text-sm"
          >
            {report.data?.currencies.map((code) => (
              <option key={code}>{code}</option>
            ))}
          </select>
        )}
      </div>
      <ErrorNote error={report.error} onRetry={() => report.refetch()} />
      {report.isPending && (
        <Card>
          <Loading />
        </Card>
      )}
      {report.data && <Report report={report.data} />}
    </>
  );
}

function Report({ report }: { report: SpendingReport }) {
  const money = (amount: number) => formatMoney(amount, report.currency);
  const [previous, current] = report.months.slice(-2);
  const difference = current.spent - previous.spent;

  return (
    <div className="space-y-4">
      <div className="grid gap-4 sm:grid-cols-2">
        <Card>
          <p className="text-sm text-muted">You spent</p>
          <p className="mt-1 text-3xl font-semibold tracking-tight wrap-anywhere">{money(current.spent)}</p>
          <p className="mt-1 text-sm text-muted">
            {difference === 0
              ? `Same as in ${formatMonth(previous.month)}`
              : `${money(Math.abs(difference))} ${difference > 0 ? "more" : "less"} than in ${formatMonth(previous.month)}`}
          </p>
        </Card>
        <Card>
          <p className="text-sm text-muted">You paid up front</p>
          <p className="mt-1 text-3xl font-semibold tracking-tight wrap-anywhere">{money(current.paid)}</p>
          <p className="mt-1 text-sm text-muted">Including what you covered for others</p>
        </Card>
      </div>
      <MonthlyChart months={report.months} currency={report.currency} />
      <div className="grid items-start gap-4 lg:grid-cols-2">
        <Card title={`By category, ${formatMonth(report.month)}`}>
          {report.categories.length === 0 ? (
            <Empty>Nothing spent this month.</Empty>
          ) : (
            <BarList
              rows={report.categories.map((row) => ({
                key: row.category,
                label: CATEGORIES[row.category],
                value: row.spent,
              }))}
              format={money}
            />
          )}
        </Card>
        <Card title={`By group, ${formatMonth(report.month)}`}>
          {report.groups.length === 0 ? (
            <Empty>Nothing spent this month.</Empty>
          ) : (
            <BarList
              rows={report.groups.map((row) => ({ key: row.groupId, label: row.name, value: row.spent }))}
              format={money}
            />
          )}
        </Card>
      </div>
    </div>
  );
}
