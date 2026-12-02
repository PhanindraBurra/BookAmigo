"use client";

import { useState, useTransition } from "react";
import { WEEKDAY_SHORT, type DayHours } from "@/lib/weeklyHours";
import { setAvailability } from "./actions";

const TIME_INPUT = "w-full rounded-lg border border-slate-300 px-2 py-1.5 text-sm disabled:bg-slate-50 disabled:text-slate-300";

// Each weekday: on/off, its own start and end, and an optional break.
export function WeeklyHoursForm({ initial }: { initial: DayHours[] }) {
  const [days, setDays] = useState(initial);
  const [message, setMessage] = useState<{ ok: boolean; text: string } | null>(null);
  const [pending, startTransition] = useTransition();

  const update = (day: number, change: Partial<DayHours>) =>
    setDays((all) => all.map((d) => (d.day === day ? { ...d, ...change } : d)));

  function copyToAll(from: DayHours) {
    setDays((all) => all.map((d) => (d.on ? { ...from, day: d.day, on: true } : d)));
  }

  function submit(formData: FormData) {
    setMessage(null);
    startTransition(async () => {
      const res = await setAvailability(formData);
      setMessage(
        res.ok
          ? {
              ok: res.workingDays > 0,
              text:
                res.workingDays > 0
                  ? "Saved. Customers can book you in these hours."
                  : "Saved, but with no working days customers can't book you.",
            }
          : { ok: false, text: res.error }
      );
    });
  }

  // Monday first, Sunday last.
  const ordered = [...days.slice(1), days[0]];

  return (
    <form action={submit} className="flex flex-col gap-2">
      {ordered.map((d) => {
        const hasBreak = d.breakStart !== "" || d.breakEnd !== "";
        return (
          <div key={d.day} className={`rounded-lg border p-2.5 ${d.on ? "border-slate-200" : "border-dashed border-slate-200"}`}>
            <div className="flex items-center justify-between gap-2">
              <label className="flex items-center gap-2 text-sm font-medium text-slate-800">
                <input
                  type="checkbox"
                  name={`day_${d.day}_on`}
                  checked={d.on}
                  onChange={(e) => update(d.day, { on: e.target.checked })}
                />
                {WEEKDAY_SHORT[d.day]}
                {!d.on && <span className="text-xs font-normal text-slate-400">Not working</span>}
              </label>
              {d.on && (
                <button type="button" onClick={() => copyToAll(d)} className="text-xs text-teal-700 hover:underline">
                  Use for all working days
                </button>
              )}
            </div>

            {d.on && (
              <div className="mt-2 flex flex-col gap-2">
                <div className="grid grid-cols-2 gap-2">
                  <label className="flex flex-col gap-0.5 text-xs text-slate-500">
                    From
                    <input type="time" name={`day_${d.day}_start`} value={d.start} onChange={(e) => update(d.day, { start: e.target.value })} className={TIME_INPUT} />
                  </label>
                  <label className="flex flex-col gap-0.5 text-xs text-slate-500">
                    To
                    <input type="time" name={`day_${d.day}_end`} value={d.end} onChange={(e) => update(d.day, { end: e.target.value })} className={TIME_INPUT} />
                  </label>
                </div>
                {hasBreak ? (
                  <div className="grid grid-cols-[1fr_1fr_auto] items-end gap-2">
                    <label className="flex flex-col gap-0.5 text-xs text-slate-500">
                      Break from
                      <input type="time" name={`day_${d.day}_bstart`} value={d.breakStart} onChange={(e) => update(d.day, { breakStart: e.target.value })} className={TIME_INPUT} />
                    </label>
                    <label className="flex flex-col gap-0.5 text-xs text-slate-500">
                      Break to
                      <input type="time" name={`day_${d.day}_bend`} value={d.breakEnd} onChange={(e) => update(d.day, { breakEnd: e.target.value })} className={TIME_INPUT} />
                    </label>
                    <button type="button" onClick={() => update(d.day, { breakStart: "", breakEnd: "" })} className="pb-2 text-xs text-slate-500 hover:underline">
                      Remove
                    </button>
                  </div>
                ) : (
                  <button
                    type="button"
                    onClick={() => update(d.day, { breakStart: "13:00", breakEnd: "14:00" })}
                    className="self-start text-xs text-teal-700 hover:underline"
                  >
                    + Add a break
                  </button>
                )}
              </div>
            )}
          </div>
        );
      })}

      {message && <p className={`text-sm ${message.ok ? "text-teal-700" : "text-rose-600"}`}>{message.text}</p>}
      <button
        disabled={pending}
        className="self-start rounded-lg bg-teal-600 px-4 py-2 text-sm font-medium text-white hover:bg-teal-700 disabled:opacity-60"
      >
        {pending ? "Saving..." : "Save working hours"}
      </button>
    </form>
  );
}
