"use client";

import { useState, useTransition } from "react";
import { useRouter } from "next/navigation";
import { acceptJob, rejectJob, advanceJobStatus } from "../actions";

const NEXT_LABEL: Record<string, string> = {
  ACCEPTED: "Start traveling",
  ON_THE_WAY: "Mark arrived",
  ARRIVED: "Start service",
  IN_PROGRESS: "Mark completed",
};

export function JobActions({ bookingId, status }: { bookingId: string; status: string }) {
  const router = useRouter();
  const [pending, startTransition] = useTransition();
  const [rejecting, setRejecting] = useState(false);
  const [reason, setReason] = useState("");
  const [error, setError] = useState<string | null>(null);

  if (status === "AWAITING_AGENT") {
    if (rejecting) {
      return (
        <div className="rounded-xl border border-rose-200 bg-rose-50 p-3">
          <input
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            placeholder="Reason for declining"
            className="mb-2 w-full rounded-lg border border-rose-200 px-3 py-2 text-sm outline-none"
          />
          {error && <p className="mb-2 text-xs text-rose-700">{error}</p>}
          <div className="flex gap-2">
            <button
              onClick={() => setRejecting(false)}
              className="flex-1 rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
            >
              Back
            </button>
            <button
              disabled={pending || !reason.trim()}
              onClick={() =>
                startTransition(async () => {
                  const res = await rejectJob(bookingId);
                  if (!res.ok) setError(res.error ?? "Could not decline.");
                  else router.refresh();
                })
              }
              className="flex-1 rounded-lg bg-rose-600 px-3 py-2 text-sm font-medium text-white disabled:opacity-60"
            >
              Confirm decline
            </button>
          </div>
        </div>
      );
    }
    return (
      <div className="flex gap-2">
        <button
          onClick={() => setRejecting(true)}
          className="flex-1 rounded-lg border border-rose-200 px-4 py-2.5 text-sm font-medium text-rose-600 hover:bg-rose-50"
        >
          Decline
        </button>
        <button
          disabled={pending}
          onClick={() =>
            startTransition(async () => {
              await acceptJob(bookingId);
              router.refresh();
            })
          }
          className="flex-1 rounded-lg bg-teal-600 px-4 py-2.5 text-sm font-medium text-white hover:bg-teal-700 disabled:opacity-60"
        >
          {pending ? "Accepting..." : "Accept job"}
        </button>
      </div>
    );
  }

  const nextLabel = NEXT_LABEL[status];
  if (!nextLabel) return null;

  return (
    <button
      disabled={pending}
      onClick={() =>
        startTransition(async () => {
          await advanceJobStatus(bookingId, "IN_PROGRESS");
          router.refresh();
        })
      }
      className="w-full rounded-lg bg-teal-600 px-4 py-2.5 text-sm font-medium text-white hover:bg-teal-700 disabled:opacity-60"
    >
      {pending ? "Updating..." : nextLabel}
    </button>
  );
}
