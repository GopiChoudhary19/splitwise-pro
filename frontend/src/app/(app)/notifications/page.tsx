"use client";

import { useQuery } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { Button, Card, Empty, ErrorNote, Loading, PageHeader } from "@/components/ui";
import { api } from "@/lib/api";
import { formatTime } from "@/lib/format";
import type { AppNotification, Inbox } from "@/lib/types";
import { useChange } from "@/lib/use-change";

function linkFor(notification: AppNotification) {
  if (notification.type === "GROUP_INVITE") return "/groups";
  return notification.groupId ? `/groups/${notification.groupId}` : null;
}

export default function NotificationsPage() {
  const router = useRouter();
  const inbox = useQuery({ queryKey: ["notifications"], queryFn: () => api.get<Inbox>("/api/notifications") });
  const readAll = useChange(() => api.post("/api/notifications/read-all"));
  const read = useChange((id: string) => api.post(`/api/notifications/${id}/read`));

  function open(notification: AppNotification) {
    if (!notification.read) read.mutate(notification.id);
    const link = linkFor(notification);
    if (link) router.push(link);
  }

  return (
    <>
      <PageHeader
        title="Alerts"
        note="New expenses, payments and reminders."
        action={
          !!inbox.data?.unreadCount && (
            <Button variant="secondary" disabled={readAll.isPending} onClick={() => readAll.mutate()}>
              Mark all as read
            </Button>
          )
        }
      />
      <Card>
        <ErrorNote error={inbox.error ?? readAll.error} onRetry={() => inbox.refetch()} />
        {inbox.isPending && <Loading />}
        {inbox.data?.items.length === 0 && <Empty>Nothing yet. You’ll hear about new expenses and payments here.</Empty>}
        <ul className="divide-y divide-line">
          {inbox.data?.items.map((notification) => (
            <li key={notification.id}>
              <button
                type="button"
                onClick={() => open(notification)}
                className="flex w-full cursor-pointer items-start gap-3 rounded-lg py-3 text-left text-sm"
              >
                <span
                  className={`mt-1.5 size-2 shrink-0 rounded-full ${notification.read ? "bg-transparent" : "bg-owe"}`}
                />
                <span className="min-w-0">
                  {!notification.read && <span className="sr-only">Unread: </span>}
                  <span className={`block wrap-anywhere ${notification.read ? "text-muted" : "font-medium"}`}>
                    {notification.message}
                  </span>
                  <span className="text-muted">{formatTime(notification.createdAt)}</span>
                </span>
              </button>
            </li>
          ))}
        </ul>
      </Card>
    </>
  );
}
