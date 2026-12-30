export function formatMoney(amount: number, currency: string) {
  return new Intl.NumberFormat(currency === "INR" ? "en-IN" : "en", {
    style: "currency",
    currency,
  }).format(amount);
}

export function formatCompact(amount: number, currency: string) {
  return new Intl.NumberFormat(currency === "INR" ? "en-IN" : "en", {
    notation: "compact",
    maximumFractionDigits: 1,
  }).format(amount);
}

/** Today in the user's own time zone, as yyyy-MM-dd. */
export function today() {
  return new Date().toLocaleDateString("en-CA");
}

/** For plain dates (yyyy-MM-dd), which must not shift with the time zone. */
export function formatDate(date: string) {
  return new Date(`${date}T00:00:00`).toLocaleDateString("en-GB", { day: "numeric", month: "short", year: "numeric" });
}

export function formatMonth(month: string, style: "short" | "long" = "long") {
  return new Date(`${month}-01T00:00:00`).toLocaleDateString("en-GB", {
    month: style,
    ...(style === "long" && { year: "numeric" }),
  });
}

export function shiftMonth(month: string, by: number) {
  const [year, index] = month.split("-").map(Number);
  const shifted = new Date(year, index - 1 + by, 1);
  return `${shifted.getFullYear()}-${String(shifted.getMonth() + 1).padStart(2, "0")}`;
}

export function formatTime(instant: string) {
  return new Date(instant).toLocaleString("en-GB", { day: "numeric", month: "short", hour: "2-digit", minute: "2-digit" });
}

/** Reads what someone typed as whole cents, so sums are exact. Null when it isn't a valid amount. */
export function parseCents(text: string): number | null {
  const match = /^(\d{1,9})(?:\.(\d{1,2}))?$/.exec(text.trim());
  if (!match) return null;
  return Number(match[1]) * 100 + Number((match[2] ?? "").padEnd(2, "0"));
}
