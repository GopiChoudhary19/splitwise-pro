"use client";

import { useState } from "react";
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import { Button, Card } from "@/components/ui";
import { formatCompact, formatMoney, formatMonth } from "@/lib/format";
import type { SpendingReport } from "@/lib/types";

const SERIES = [
  { key: "spent", label: "Your share", color: "var(--series-1)" },
  { key: "paid", label: "Paid up front", color: "var(--series-2)" },
] as const;

export function MonthlyChart({ months, currency }: { months: SpendingReport["months"]; currency: string }) {
  const [asTable, setAsTable] = useState(false);
  return (
    <Card
      title="Last six months"
      action={
        <Button small variant="quiet" onClick={() => setAsTable(!asTable)}>
          {asTable ? "Show chart" : "Show table"}
        </Button>
      }
    >
      {asTable ? (
        <table className="w-full text-sm">
          <thead>
            <tr className="border-b border-line text-left text-muted">
              <th className="py-2 font-medium">Month</th>
              {SERIES.map((series) => (
                <th key={series.key} className="py-2 text-right font-medium">
                  {series.label}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {months.map((row) => (
              <tr key={row.month} className="border-b border-line last:border-0">
                <td className="py-2">{formatMonth(row.month)}</td>
                {SERIES.map((series) => (
                  <td key={series.key} className="py-2 text-right tabular-nums">
                    {formatMoney(row[series.key], currency)}
                  </td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      ) : (
        <>
          <ul className="mb-3 flex gap-4 text-sm text-muted">
            {SERIES.map((series) => (
              <li key={series.key} className="flex items-center gap-2">
                <span className="size-2.5 rounded-sm" style={{ background: series.color }} />
                {series.label}
              </li>
            ))}
          </ul>
          <div className="h-64">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={months} barGap={2} maxBarSize={24} margin={{ top: 4, right: 0, bottom: 0, left: 0 }}>
                <CartesianGrid vertical={false} stroke="var(--line)" />
                <XAxis
                  dataKey="month"
                  tickFormatter={(month: string) => formatMonth(month, "short")}
                  tick={{ fill: "var(--muted)", fontSize: 12 }}
                  tickLine={false}
                  axisLine={{ stroke: "var(--line)" }}
                />
                <YAxis
                  tickFormatter={(value: number) => formatCompact(value, currency)}
                  tick={{ fill: "var(--muted)", fontSize: 12 }}
                  tickLine={false}
                  axisLine={false}
                  width={44}
                />
                <Tooltip
                  cursor={{ fill: "var(--accent-soft)" }}
                  content={({ active, payload }) => {
                    const row = payload?.[0]?.payload as SpendingReport["months"][number] | undefined;
                    if (!active || !row) return null;
                    return (
                      <div className="rounded-lg border border-line bg-surface p-3 text-sm shadow-lg">
                        <p className="mb-1 font-medium">{formatMonth(row.month)}</p>
                        {SERIES.map((series) => (
                          <p key={series.key} className="flex items-center gap-2">
                            <span className="size-2.5 rounded-sm" style={{ background: series.color }} />
                            <span className="text-muted">{series.label}</span>
                            <span className="ml-auto pl-4 font-medium tabular-nums">
                              {formatMoney(row[series.key], currency)}
                            </span>
                          </p>
                        ))}
                      </div>
                    );
                  }}
                />
                {SERIES.map((series) => (
                  <Bar
                    key={series.key}
                    dataKey={series.key}
                    fill={series.color}
                    radius={[4, 4, 0, 0]}
                    isAnimationActive={false}
                  />
                ))}
              </BarChart>
            </ResponsiveContainer>
          </div>
        </>
      )}
    </Card>
  );
}
