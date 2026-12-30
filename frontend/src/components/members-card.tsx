"use client";

import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { Avatar, Button, Card, ConfirmDialog, ErrorNote } from "@/components/ui";
import { api } from "@/lib/api";
import { useMe } from "@/lib/auth";
import { formatMoney } from "@/lib/format";
import type { GroupDetail, Member, SentInvite } from "@/lib/types";
import { useChange } from "@/lib/use-change";

export function MembersCard({
  group,
  onInvite,
  onLeft,
}: {
  group: GroupDetail;
  onInvite: () => void;
  onLeft: () => void;
}) {
  const me = useMe();
  const [removing, setRemoving] = useState<Member | null>(null);
  const invites = useQuery({
    queryKey: ["group-invites", group.id],
    queryFn: () => api.get<SentInvite[]>(`/api/groups/${group.id}/invites`),
  });
  const remove = useChange(
    async (member: Member) => {
      await api.delete(`/api/groups/${group.id}/members/${member.id}`);
      return member;
    },
    (member) => {
      setRemoving(null);
      if (member.id === me.id) onLeft();
    },
  );
  const cancel = useChange((invite: SentInvite) => api.delete(`/api/groups/${group.id}/invites/${invite.id}`));
  const resend = useChange(async (invite: SentInvite) => {
    const { emailSent } = await api.post<{ emailSent: boolean }>(
      `/api/groups/${group.id}/invites/${invite.id}/resend`,
    );
    if (!emailSent) throw new Error(`Couldn’t email ${invite.email}. Try again later, or tell them yourself.`);
    return invite;
  });
  const largest = Math.max(...group.members.map((member) => Math.abs(member.balance)));
  const leaving = removing?.id === me.id;

  return (
    <Card
      title="Members"
      action={
        <Button small variant="secondary" onClick={onInvite}>
          Invite
        </Button>
      }
    >
      <ul className="space-y-4">
        {group.members.map((member) => (
          <li key={member.id}>
            <div className="flex items-center gap-3">
              <Avatar name={member.name} />
              <div className="min-w-0 flex-1">
                <p className="truncate text-sm font-medium">
                  {member.name}
                  {member.id === me.id && " (you)"}
                </p>
                <p className="truncate text-xs text-muted">
                  {member.role === "ADMIN" && "Admin · "}
                  {member.email}
                </p>
              </div>
              {(member.id === me.id || group.myRole === "ADMIN") && (
                <Button
                  small
                  variant="quiet"
                  aria-label={member.id === me.id ? "Leave group" : `Remove ${member.name}`}
                  onClick={() => {
                    remove.reset();
                    setRemoving(member);
                  }}
                >
                  {member.id === me.id ? "Leave" : "Remove"}
                </Button>
              )}
            </div>
            <BalanceBar balance={member.balance} largest={largest} currency={group.currency} />
          </li>
        ))}
        {invites.data?.map((invite) => (
          <li key={invite.id} className="text-sm">
            <div>
              <p className="wrap-anywhere">{invite.email}</p>
              <p className="text-xs text-muted">
                {resend.isSuccess && resend.data.id === invite.id ? "Email sent again" : "Invited, not joined yet"}
              </p>
            </div>
            <div className="-ml-3 mt-1 flex">
              <Button
                small
                variant="quiet"
                aria-label={`Resend email to ${invite.email}`}
                disabled={resend.isPending}
                onClick={() => resend.mutate(invite)}
              >
                Resend email
              </Button>
              <Button
                small
                variant="quiet"
                aria-label={`Cancel invite for ${invite.email}`}
                disabled={cancel.isPending}
                onClick={() => cancel.mutate(invite)}
              >
                Cancel
              </Button>
            </div>
          </li>
        ))}
      </ul>
      <div className="mt-3">
        <ErrorNote error={cancel.error ?? resend.error ?? invites.error} />
      </div>
      {removing && (
        <ConfirmDialog
          title={leaving ? "Leave this group?" : `Remove ${removing.name}?`}
          confirmLabel={leaving ? "Leave group" : "Remove"}
          pending={remove.isPending}
          error={remove.error}
          onConfirm={() => remove.mutate(removing)}
          onClose={() => setRemoving(null)}
        >
          {leaving
            ? "You’ll lose access to its expenses. You can only come back with a new invite."
            : "They’ll lose access to this group. Past expenses keep their name."}
        </ConfirmDialog>
      )}
    </Card>
  );
}

/** A balance drawn from a center line: owes to the left, gets back to the right. */
function BalanceBar({ balance, largest, currency }: { balance: number; largest: number; currency: string }) {
  const width = largest === 0 ? 0 : (Math.abs(balance) / largest) * 50;
  const owes = balance < 0;
  return (
    <div className="mt-2 pl-12">
      <div className="relative h-1.5 rounded-full bg-page" aria-hidden>
        <span
          className={`absolute inset-y-0 rounded-full ${owes ? "bg-owe" : "bg-gain"}`}
          style={owes ? { right: "50%", width: `${width}%` } : { left: "50%", width: `${width}%` }}
        />
        <span className="absolute inset-y-[-3px] left-1/2 w-px bg-muted" />
      </div>
      <p className="mt-1 text-xs text-muted tabular-nums">
        {balance === 0
          ? "Settled up"
          : `${owes ? "Owes" : "Gets back"} ${formatMoney(Math.abs(balance), currency)}`}
      </p>
    </div>
  );
}
