/** Ranked amounts as horizontal bars, each labeled with its value and its share of the total. */
export function BarList({
  rows,
  format,
}: {
  rows: { key: string; label: string; value: number }[];
  format: (value: number) => string;
}) {
  const largest = Math.max(...rows.map((row) => row.value));
  const total = rows.reduce((sum, row) => sum + row.value, 0);
  return (
    <ul className="space-y-3">
      {rows.map((row) => (
        <li key={row.key} title={`${((row.value / total) * 100).toFixed(1)}% of the month`}>
          <div className="mb-1 flex justify-between gap-4 text-sm">
            <span className="truncate">{row.label}</span>
            <span className="font-medium tabular-nums">{format(row.value)}</span>
          </div>
          <div className="h-2.5" aria-hidden>
            <div
              className="h-full min-w-0.5 rounded-r bg-(--series-1)"
              style={{ width: `${(row.value / largest) * 100}%` }}
            />
          </div>
        </li>
      ))}
    </ul>
  );
}
