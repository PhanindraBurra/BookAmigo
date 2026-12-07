"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import { Pencil, Trash2 } from "lucide-react";
import { formatAddress } from "@/lib/address";
import { AddressForm, type EditableAddress } from "./AddressForm";
import { deleteAddress } from "./actions";

export function SavedAddresses({
  addresses,
  defaults,
}: {
  addresses: (EditableAddress & { inUse: boolean })[];
  defaults: { contactName: string; contactPhone: string };
}) {
  const router = useRouter();
  // null = closed, "new" = adding, otherwise the id being edited
  const [editing, setEditing] = useState<string | null>(null);

  function done() {
    setEditing(null);
    router.refresh();
  }

  return (
    <div className="flex flex-col gap-2">
      {addresses.map((a) =>
        editing === a.id ? (
          <div key={a.id} className="rounded-lg border border-teal-300 p-3">
            <AddressForm initial={a} defaults={defaults} onDone={done} />
          </div>
        ) : (
          <div key={a.id} className="flex items-start justify-between gap-3 rounded-lg border border-slate-200 p-3">
            <div className="min-w-0">
              <p className="text-sm font-medium text-slate-900">{a.label}</p>
              <p className="text-xs text-slate-500">{formatAddress({ line1: a.line1, landmark: a.landmark, city: a.city, pincode: "" })}</p>
              {a.contactName && (
                <p className="text-xs text-slate-400">
                  {a.contactName} · {a.contactPhone}
                </p>
              )}
            </div>
            <div className="flex shrink-0 gap-3">
              <button onClick={() => setEditing(a.id)} aria-label={`Edit ${a.label}`} className="text-slate-400 hover:text-teal-600">
                <Pencil className="h-4 w-4" />
              </button>
              {!a.inUse && (
                <form action={async () => { await deleteAddress(a.id); }}>
                  <button aria-label={`Delete ${a.label}`} className="text-slate-400 hover:text-rose-500">
                    <Trash2 className="h-4 w-4" />
                  </button>
                </form>
              )}
            </div>
          </div>
        )
      )}
      {addresses.length === 0 && <p className="text-sm text-slate-500">No saved addresses yet.</p>}

      {editing === "new" ? (
        <div className="mt-2 border-t border-slate-100 pt-3">
          <AddressForm defaults={defaults} onDone={done} />
        </div>
      ) : (
        <button
          onClick={() => setEditing("new")}
          className="mt-2 self-start rounded-lg border border-teal-600 px-4 py-2 text-sm font-medium text-teal-600 hover:bg-teal-50"
        >
          + Add address
        </button>
      )}
    </div>
  );
}
