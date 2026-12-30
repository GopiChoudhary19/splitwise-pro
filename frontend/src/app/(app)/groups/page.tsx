"use client";

import { useQuery } from "@tanstack/react-query";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { GroupDialog, InviteBanner } from "@/components/group-forms";
import { Balance, Button, Card, Empty, ErrorNote, Loading, PageHeader } from "@/components/ui";
import { api } from "@/lib/api";
import type { GroupListItem, ReceivedInvite } from "@/lib/types";

export default function GroupsPage() {
  const router = useRouter();
  const [creating, setCreating] = useState(false);
  const groups = useQuery({ queryKey: ["groups"], queryFn: () => api.get<GroupListItem[]>("/api/groups") });
  const invites = useQuery({ queryKey: ["invites"], queryFn: () => api.get<ReceivedInvite[]>("/api/invites") });

  return (
    <>
      <PageHeader title="Groups" action={<Button onClick={() => setCreating(true)}>New group</Button>} />
      {invites.data?.map((invite) => <InviteBanner key={invite.id} invite={invite} />)}
      <ErrorNote error={groups.error} onRetry={() => groups.refetch()} />
      {groups.isPending && (
        <Card>
          <Loading />
        </Card>
      )}
      {groups.data?.length === 0 && (
        <Card>
          <Empty action={<Button onClick={() => setCreating(true)}>Create a group</Button>}>
            You’re not in any groups yet. Create one, then invite people by email.
          </Empty>
        </Card>
      )}
      <ul className="grid gap-4 sm:grid-cols-2">
        {groups.data?.map((group) => (
          <li key={group.id} className="min-w-0">
            <Link
              href={`/groups/${group.id}`}
              className="flex h-full flex-col justify-between gap-6 rounded-xl border border-line bg-surface p-5 transition hover:border-accent"
            >
              <span>
                <span className="block font-semibold wrap-anywhere">{group.name}</span>
                {group.description && (
                  <span className="mt-1 line-clamp-2 text-sm wrap-anywhere text-muted">{group.description}</span>
                )}
              </span>
              <span className="flex items-end justify-between gap-4">
                <span className="text-sm text-muted">
                  {group.memberCount} {group.memberCount === 1 ? "member" : "members"} · {group.currency}
                </span>
                <Balance amount={group.myBalance} currency={group.currency} />
              </span>
            </Link>
          </li>
        ))}
      </ul>
      {creating && (
        <GroupDialog onClose={() => setCreating(false)} onSaved={(group) => router.push(`/groups/${group.id}`)} />
      )}
    </>
  );
}
