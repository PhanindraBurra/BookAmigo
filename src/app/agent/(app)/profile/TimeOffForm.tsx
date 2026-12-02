"use client";

import { useState, useTransition } from "react";
import { addTimeOff, removeTimeOff } from "./actions";

const dateLabel = (key: string) =>
  new Date(`${key}T00:00`).toLocaleDateString("en-IN", { weekday: "short", day: "numeric", month: "short", year: "numeric" });

// Whole days off (holidays, personal days). Customers can't book these dates.
export function TimeOffForm({ upcoming, today }: { upcoming: { id: string; date: string }[]; today: string }) {
  const [date, setDate] = useState("");
  const [message, setMessage] = useState<{ ok: boolean; text: string } | null>(null);
  const [pending, startTransition] = useTransition();

  function add() {
    setMessage(null);
    startTransition(async () => {
      const res = await addTimeOff(date);
      if (!res.ok) return setMessage({ ok: false, text: res.error });
      setDate("");
      setMessage(
        res.jobsThatDay > 0
          ? {
              ok: false,
              text: `Added. You already have ${res.jobsThatDay} ${res.jobsThatDay === 1 ? "job" : "jobs"} that day — they stay booked, so do them or contact the customer.`,
            }
          : { ok: true, text: "Added. Customers can't book you on that day." }
      );
    });
  }

  return (
    <div className="flex flex-col gap-3">
      <div className="flex gap-2">
        <input
          type="date"
          min={today}
          value={date}
          onChange={(e) => setDate(e.target.value)}
          className="flex-1 rounded-lg border border-slate-300 px-2 py-1.5 text-sm"
          aria-label="Day off"
        />
        <button
          type="button"
          onClick={add}
          disabled={pending || !date}
          className="rounded-lg bg-teal-600 px-4 py-1.5 text-sm font-medium text-white hover:bg-teal-700 disabled:opacity-60"
        >
          Add day off
        </button>
      </div>
      {message && <p className={`text-sm ${message.ok ? "text-teal-700" : "text-amber-700"}`}>{message.text}</p>}
      {upcoming.length > 0 ? (
        <ul className="flex flex-col gap-1.5">
          {upcoming.map((t) => (
            <li key={t.id} className="flex items-center justify-between rounded-lg bg-slate-50 px-3 py-2 text-sm text-slate-700">
              {dateLabel(t.date)}
              <button
                type="button"
                onClick={() => startTransition(() => removeTimeOff(t.id))}
                disabled={pending}
                className="text-xs text-rose-600 hover:underline"
              >
                Remove
              </button>
            </li>
          ))}
        </ul>
      ) : (
        <p className="text-xs text-slate-400">No days off planned.</p>
      )}
    </div>
  );
}
