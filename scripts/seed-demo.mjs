// Fills a local, running app with demo data: node scripts/seed-demo.mjs
// Sign in as asha.rao@example.com, ben.thomas@example.com, cara.lim@example.com or dev.mehta@example.com.
const BASE = "http://localhost:3000";
const PASSWORD = "demo-pass-123";

async function call(user, method, path, body) {
  const response = await fetch(BASE + path, {
    method,
    headers: {
      ...(user && { Authorization: `Bearer ${user.token}` }),
      ...(body && { "Content-Type": "application/json" }),
    },
    body: body && JSON.stringify(body),
  });
  if (!response.ok) throw new Error(`${method} ${path}: ${response.status} ${await response.text()}`);
  return response.status === 204 ? null : response.json();
}

async function register(name) {
  const email = `${name.toLowerCase().replace(" ", ".")}@example.com`;
  const session = await call(null, "POST", "/api/auth/register", { name, email, password: PASSWORD });
  return { ...session.user, token: session.accessToken };
}

async function createGroup(owner, group, members) {
  const { id } = await call(owner, "POST", "/api/groups", group);
  for (const member of members) {
    const invite = await call(owner, "POST", `/api/groups/${id}/invites`, { email: member.email });
    await call(member, "POST", `/api/invites/${invite.id}/accept`);
  }
  return id;
}

function addExpense(groupId, paidBy, people, description, category, amount, date) {
  return call(paidBy, "POST", `/api/groups/${groupId}/expenses`, {
    description, category, amount, date, paidBy: paidBy.id, splitType: "EQUAL",
    splits: people.map((person) => ({ userId: person.id })),
  });
}

/** A day in an earlier month, or in this month but never later than today. */
function dateOf(monthsAgo, day) {
  const now = new Date();
  const date = new Date(Date.UTC(now.getFullYear(), now.getMonth() - monthsAgo, monthsAgo ? day : Math.min(day, now.getDate())));
  return date.toISOString().slice(0, 10);
}

const [asha, ben, cara, dev] = await Promise.all(["Asha Rao", "Ben Thomas", "Cara Lim", "Dev Mehta"].map(register));
const flatmates = [asha, ben, cara];

const flat = await createGroup(
  asha, { name: "Flat 4B, Indiranagar", description: "Rent, bills and groceries", currency: "INR" }, [ben, cara]);
for (let month = 5; month >= 0; month--) {
  await addExpense(flat, asha, flatmates, "Rent", "RENT", 42000, dateOf(month, 1));
  await addExpense(flat, ben, flatmates, "Electricity bill", "UTILITIES", 1800 + month * 237.5, dateOf(month, 8));
  await addExpense(flat, cara, flatmates, "Groceries", "GROCERIES", 3150.4 + month * 611, dateOf(month, 12));
  await addExpense(flat, month % 2 ? ben : asha, flatmates, "Dinner at Truffles", "FOOD", 1490 + month * 320, dateOf(month, 20));
}
await call(ben, "POST", `/api/groups/${flat}/settlements`, { from: ben.id, to: asha.id, amount: 30000, note: "UPI" });

const singapore = await createGroup(ben, { name: "Singapore weekend", currency: "SGD" }, [asha]);
await addExpense(singapore, ben, [asha, ben], "Hawker centre", "FOOD", 46.5, dateOf(1, 15));

const lunches = await createGroup(dev, { name: "Office lunches", currency: "INR" }, []);
await call(dev, "POST", `/api/groups/${lunches}/invites`, { email: asha.email });

console.log("Demo data added. The accounts and password are at the top of this script.");
