"use client";

import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { useDeferredValue, useState } from "react";
import { ExpenseList, Pager } from "@/components/expense-list";
import { Button, Card, Empty, ErrorNote, Input, Loading, PageHeader, Select } from "@/components/ui";
import { api } from "@/lib/api";
import { CATEGORIES, type Expense, type GroupListItem, type Page } from "@/lib/types";

const NO_FILTERS = { q: "", groupId: "", category: "", from: "", to: "" };

export default function ExpensesPage() {
  const [filters, setFilters] = useState(NO_FILTERS);
  const [page, setPage] = useState(0);
  const applied = useDeferredValue(filters);
  const filtered = Object.values(filters).some(Boolean);

  const groups = useQuery({ queryKey: ["groups"], queryFn: () => api.get<GroupListItem[]>("/api/groups") });
  const expenses = useQuery({
    queryKey: ["expenses", "search", applied, page],
    queryFn: () => {
      const query = new URLSearchParams(Object.entries(applied).filter(([, value]) => value));
      query.set("page", String(page));
      return api.get<Page<Expense>>(`/api/expenses?${query}`);
    },
    placeholderData: keepPreviousData,
  });

  function change(name: keyof typeof NO_FILTERS, value: string) {
    setFilters({ ...filters, [name]: value });
    setPage(0);
  }

  return (
    <>
      <PageHeader title="Expenses" note="Everything spent in your groups, newest first." />
      <Card className="mb-4">
        <div className="grid grid-cols-2 gap-4 lg:grid-cols-5">
          <div className="col-span-2 lg:col-span-1">
            <Input
              label="Search"
              type="search"
              placeholder="Dinner"
              value={filters.q}
              onChange={(e) => change("q", e.target.value)}
            />
          </div>
          <Select label="Group" value={filters.groupId} onChange={(e) => change("groupId", e.target.value)}>
            <option value="">All groups</option>
            {groups.data?.map((group) => (
              <option key={group.id} value={group.id}>
                {group.name}
              </option>
            ))}
          </Select>
          <Select label="Category" value={filters.category} onChange={(e) => change("category", e.target.value)}>
            <option value="">All categories</option>
            {Object.entries(CATEGORIES).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </Select>
          <Input label="From" type="date" value={filters.from} onChange={(e) => change("from", e.target.value)} />
          <Input label="To" type="date" value={filters.to} onChange={(e) => change("to", e.target.value)} />
        </div>
      </Card>
      <Card
        title={expenses.data ? `${expenses.data.totalItems} ${expenses.data.totalItems === 1 ? "expense" : "expenses"}` : undefined}
        action={
          filtered && (
            <Button
              small
              variant="quiet"
              onClick={() => {
                setFilters(NO_FILTERS);
                setPage(0);
              }}
            >
              Clear filters
            </Button>
          )
        }
      >
        <ErrorNote error={expenses.error} onRetry={() => expenses.refetch()} />
        {expenses.isPending && <Loading />}
        {expenses.data?.totalItems === 0 && (
          <Empty>
            {filtered ? "Nothing matches these filters." : "No expenses yet. Open a group to add the first one."}
          </Empty>
        )}
        {expenses.data && (
          <>
            <ExpenseList expenses={expenses.data.items} showGroup />
            <Pager page={expenses.data.page} totalPages={expenses.data.totalPages} onChange={setPage} />
          </>
        )}
      </Card>
    </>
  );
}
