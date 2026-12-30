export type Person = { id: string; name: string };
export type Me = Person & { email: string };

export type GroupListItem = {
  id: string;
  name: string;
  description: string;
  currency: string;
  memberCount: number;
  /** Positive: you are owed money. Negative: you owe. */
  myBalance: number;
};

export type Member = Person & { email: string; role: "ADMIN" | "MEMBER"; balance: number };
export type Debt = { from: Person; to: Person; amount: number };

export type GroupDetail = {
  id: string;
  name: string;
  description: string;
  currency: string;
  createdAt: string;
  myRole: "ADMIN" | "MEMBER";
  members: Member[];
  debts: Debt[];
};

export type SentInvite = { id: string; email: string; createdAt: string };
export type InviteResult = { invite: SentInvite; emailSent: boolean };
export type ReceivedInvite = { id: string; groupId: string; groupName: string; invitedBy: string; createdAt: string };

export const CATEGORIES = {
  FOOD: "Food & drink",
  GROCERIES: "Groceries",
  RENT: "Rent",
  UTILITIES: "Utilities",
  TRANSPORT: "Transport",
  TRAVEL: "Travel",
  ENTERTAINMENT: "Entertainment",
  SHOPPING: "Shopping",
  HEALTH: "Health",
  OTHER: "Other",
} as const;
export type Category = keyof typeof CATEGORIES;

export const CURRENCIES = ["INR", "USD", "EUR", "GBP", "AUD", "CAD", "SGD", "AED"] as const;

export type SplitType = "EQUAL" | "EXACT";

export type Expense = {
  id: string;
  groupId: string;
  groupName: string;
  currency: string;
  description: string;
  category: Category;
  amount: number;
  paidBy: Person;
  splitType: SplitType;
  date: string;
  createdBy: Person;
  splits: { user: Person; amount: number }[];
  editable: boolean;
};

export type Page<T> = { items: T[]; page: number; totalPages: number; totalItems: number };

export type Settlement = {
  id: string;
  from: Person;
  to: Person;
  amount: number;
  note: string;
  createdAt: string;
  deletable: boolean;
};

export type AppNotification = {
  id: string;
  groupId: string | null;
  type: string;
  message: string;
  read: boolean;
  createdAt: string;
};
export type Inbox = { unreadCount: number; items: AppNotification[] };

export type SpendingReport = {
  currency: string;
  currencies: string[];
  month: string;
  months: { month: string; spent: number; paid: number }[];
  categories: { category: Category; spent: number }[];
  groups: { groupId: string; name: string; spent: number }[];
};
