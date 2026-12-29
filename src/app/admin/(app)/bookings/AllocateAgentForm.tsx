"use client";

import { useState, useTransition } from "react";
import { allocateAgentToBooking } from "./actions";

export interface AllocatableAgentOption {
  agentId: string;
  name: string;
  isOnline: boolean;
  serviceIds: string[];
}

export function AllocateAgentForm({
  bookingId,
  serviceId,
  agents,
}: {
  bookingId: string;
  serviceId: string;
  agents: AllocatableAgentOption[];
}) {
  const matching = agents.filter((a) => a.serviceIds.includes(serviceId));
  const pool = matching.length > 0 ? matching : agents;
  const [agentId, setAgentId] = useState(pool[0]?.agentId ?? "");
  const [message, setMessage] = useState<string | null>(null);
  const [isError, setIsError] = useState(false);
  const [pending, startTransition] = useTransition();

  function onAssign(e: React.FormEvent) {
    e.preventDefault();
    if (!agentId || pending) return;
    setMessage(null);
    setIsError(false);
    const fd = new FormData();
    fd.set("agentId", agentId);
    startTransition(async () => {
      const res = await allocateAgentToBooking(bookingId, fd);
      if (res.ok) {
        setMessage(`Assigned ${res.agentName}`);
        setIsError(false);
      } else {
        setMessage(res.error);
        setIsError(true);
      }
    });
  }

  return (
    <form onSubmit={onAssign} className="flex flex-col gap-1.5 min-w-[210px]">
      <div className="flex items-center gap-2">
        <select
          value={agentId}
          onChange={(e) => setAgentId(e.target.value)}
          disabled={pending || pool.length === 0}
          className="h-9 flex-1 rounded-lg border border-[#D9CEB8] bg-white px-2.5 text-xs font-medium text-[#0B1739] outline-none focus:border-[#0B1739]"
        >
          {pool.length === 0 && <option value="">No approved agents</option>}
          {pool.map((a) => (
            <option key={a.agentId} value={a.agentId}>
              {a.name} ({a.isOnline ? "Online" : "Offline"}
              {a.serviceIds.includes(serviceId) ? "" : " • Alt"})
            </option>
          ))}
        </select>
        <button
          type="submit"
          disabled={pending || !agentId}
          className="h-9 shrink-0 rounded-lg bg-[#0B1739] px-3 text-xs font-semibold text-[#FFD25A] transition hover:bg-[#132352] disabled:opacity-50"
        >
          {pending ? "Assigning..." : "Assign"}
        </button>
      </div>
      {message && (
        <p className={`text-[11px] font-medium ${isError ? "text-rose-700" : "text-emerald-700"}`}>
          {message}
        </p>
      )}
    </form>
  );
}
