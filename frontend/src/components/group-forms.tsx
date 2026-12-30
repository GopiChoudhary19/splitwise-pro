"use client";

import { useState } from "react";
import { Button, Dialog, ErrorNote, Input, Select, fieldErrors } from "@/components/ui";
import { api } from "@/lib/api";
import { CURRENCIES, type GroupDetail, type InviteResult, type ReceivedInvite } from "@/lib/types";
import { useChange } from "@/lib/use-change";

/** Creates a group, or edits the given one. */
export function GroupDialog({
  group,
  onClose,
  onSaved,
}: {
  group?: GroupDetail;
  onClose: () => void;
  onSaved: (group: GroupDetail) => void;
}) {
  const [name, setName] = useState(group?.name ?? "");
  const [description, setDescription] = useState(group?.description ?? "");
  const [currency, setCurrency] = useState(group?.currency ?? "INR");
  const save = useChange(
    () =>
      group
        ? api.put<GroupDetail>(`/api/groups/${group.id}`, { name, description })
        : api.post<GroupDetail>("/api/groups", { name, description, currency }),
    onSaved,
  );
  const errors = fieldErrors(save.error);

  return (
    <Dialog title={group ? "Edit group" : "New group"} onClose={onClose}>
      <form
        className="space-y-4"
        onSubmit={(event) => {
          event.preventDefault();
          save.mutate();
        }}
      >
        <Input
          label="Name"
          placeholder="Goa trip"
          required
          maxLength={80}
          value={name}
          onChange={(e) => setName(e.target.value)}
          error={errors.name}
        />
        <Input
          label="Description (optional)"
          maxLength={255}
          value={description}
          onChange={(e) => setDescription(e.target.value)}
          error={errors.description}
        />
        {!group && (
          <Select
            label="Currency"
            hint="Can't be changed later."
            value={currency}
            onChange={(e) => setCurrency(e.target.value)}
          >
            {CURRENCIES.map((code) => (
              <option key={code}>{code}</option>
            ))}
          </Select>
        )}
        <ErrorNote error={save.error} />
        <div className="flex justify-end">
          <Button type="submit" disabled={save.isPending}>
            {group ? "Save changes" : "Create group"}
          </Button>
        </div>
      </form>
    </Dialog>
  );
}

export function InviteDialog({ groupId, onClose }: { groupId: string; onClose: () => void }) {
  const [email, setEmail] = useState("");
  const invite = useChange(
    () => api.post<InviteResult>(`/api/groups/${groupId}/invites`, { email }),
    (result) => result.emailSent && onClose(),
  );
  if (invite.data && !invite.data.emailSent) {
    return (
      <Dialog title="Invited, but not emailed" onClose={onClose}>
        <p className="text-sm">
          {invite.data.invite.email} can join by signing in or registering with this email, but we couldn’t email them
          about it. Let them know yourself, or use “Resend email” in the members list later.
        </p>
        <div className="mt-4 flex justify-end">
          <Button onClick={onClose}>OK</Button>
        </div>
      </Dialog>
    );
  }
  return (
    <Dialog title="Invite someone" onClose={onClose}>
      <form
        className="space-y-4"
        onSubmit={(event) => {
          event.preventDefault();
          invite.mutate();
        }}
      >
        <Input
          label="Their email"
          type="email"
          hint="We'll email them a link. They join by signing in or registering with this email."
          required
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          error={fieldErrors(invite.error).email}
        />
        <ErrorNote error={invite.error} />
        <div className="flex justify-end">
          <Button type="submit" disabled={invite.isPending}>
            {invite.isPending ? "Sending…" : "Send invite"}
          </Button>
        </div>
      </form>
    </Dialog>
  );
}

export function InviteBanner({ invite }: { invite: ReceivedInvite }) {
  const answer = useChange((action: "accept" | "decline") => api.post(`/api/invites/${invite.id}/${action}`));
  return (
    <div className="mb-4 space-y-3 rounded-xl border border-accent bg-accent-soft p-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <p className="min-w-0 text-sm wrap-anywhere">
          <strong className="font-semibold">{invite.invitedBy}</strong> invited you to join{" "}
          <strong className="font-semibold">{invite.groupName}</strong>.
        </p>
        <div className="flex gap-2">
          <Button small onClick={() => answer.mutate("accept")} disabled={answer.isPending}>
            Join
          </Button>
          <Button small variant="secondary" onClick={() => answer.mutate("decline")} disabled={answer.isPending}>
            Decline
          </Button>
        </div>
      </div>
      <ErrorNote error={answer.error} />
    </div>
  );
}
