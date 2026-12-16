"use client";

import { useActionState } from "react";
import { adminLogin } from "./actions";

const INPUT =
  "rounded-xl border border-[#EDE4D3] bg-[#FAF6EE] px-3.5 py-3 text-base text-[#0B1739] outline-none transition placeholder:text-slate-400 focus:border-[#F4B624] focus:ring-2 focus:ring-[#FFD25A]/40";
const BUTTON =
  "rounded-xl bg-[#0B1739] px-4 py-3 font-semibold text-[#FAF6EE] transition hover:bg-[#132352] disabled:opacity-60";

export function SuperAdminForm() {
  const [state, action, pending] = useActionState(adminLogin, null);

  return (
    <form action={action} className="flex flex-col gap-4">
      <label className="flex flex-col gap-1.5 text-sm font-semibold text-[#0B1739]">
        Email
        <input
          type="email"
          name="email"
          required
          autoFocus
          autoComplete="username"
          className={INPUT}
        />
      </label>
      <label className="flex flex-col gap-1.5 text-sm font-semibold text-[#0B1739]">
        Password
        <input
          type="password"
          name="password"
          required
          autoComplete="current-password"
          className={INPUT}
        />
      </label>
      {state?.error && <p className="text-sm text-rose-600">{state.error}</p>}
      <button type="submit" disabled={pending} className={BUTTON}>
        {pending ? "Signing in..." : "Sign in"}
      </button>
    </form>
  );
}
