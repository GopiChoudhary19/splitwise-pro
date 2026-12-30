"use client";

import { useState } from "react";
import { Button, Dialog, ErrorNote, Input, Select, fieldErrors } from "@/components/ui";
import { api } from "@/lib/api";
import { useMe } from "@/lib/auth";
import { parseCents } from "@/lib/format";
import type { Debt, GroupDetail } from "@/lib/types";
import { useChange } from "@/lib/use-change";

/** Records a payment between the signed-in user and someone else, prefilled from a debt when there is one. */
export function PaymentDialog({ group, debt, onClose }: { group: GroupDetail; debt?: Debt; onClose: () => void }) {
  const me = useMe();
  const others = group.members.filter((member) => member.id !== me.id);
  const [direction, setDirection] = useState<"paid" | "received">(debt?.to.id === me.id ? "received" : "paid");
  const [otherId, setOtherId] = useState(
    debt ? (debt.to.id === me.id ? debt.from.id : debt.to.id) : (others[0]?.id ?? ""),
  );
  const [amount, setAmount] = useState(debt ? debt.amount.toFixed(2) : "");
  const [note, setNote] = useState("");
  const cents = parseCents(amount);

  const save = useChange(
    () =>
      api.post(`/api/groups/${group.id}/settlements`, {
        from: direction === "paid" ? me.id : otherId,
        to: direction === "paid" ? otherId : me.id,
        amount: Number(amount),
        note,
      }),
    onClose,
  );

  return (
    <Dialog title="Record a payment" onClose={onClose}>
      <form
        className="space-y-4"
        onSubmit={(event) => {
          event.preventDefault();
          if (cents) save.mutate();
        }}
      >
        <p className="text-sm text-muted">
          This only updates the balances. Send the money itself with cash, UPI or your bank.
        </p>
        <div className="grid grid-cols-2 gap-4">
          <Select
            label="Direction"
            value={direction}
            onChange={(e) => setDirection(e.target.value as "paid" | "received")}
          >
            <option value="paid">You paid</option>
            <option value="received">You received from</option>
          </Select>
          <Select label="Person" value={otherId} onChange={(e) => setOtherId(e.target.value)}>
            {others.map((member) => (
              <option key={member.id} value={member.id}>
                {member.name}
              </option>
            ))}
          </Select>
        </div>
        <Input
          label={`Amount (${group.currency})`}
          inputMode="decimal"
          required
          value={amount}
          onChange={(e) => setAmount(e.target.value)}
          error={
            fieldErrors(save.error).amount ??
            (amount && !cents ? "Enter an amount above zero, like 250 or 99.50." : undefined)
          }
        />
        <Input
          label="Note (optional)"
          placeholder="UPI"
          maxLength={255}
          value={note}
          onChange={(e) => setNote(e.target.value)}
        />
        <ErrorNote error={save.error} />
        <div className="flex justify-end">
          <Button type="submit" disabled={save.isPending || !cents}>
            Record payment
          </Button>
        </div>
      </form>
    </Dialog>
  );
}
