"use client";

import { useActionState } from "react";
import { agentLogin } from "./actions";

const INPUT =
  "w-full rounded-lg border border-slate-300 px-3 py-2.5 text-base outline-none focus:border-teal-500";
const BUTTON =
  "w-full rounded-lg bg-teal-600 px-4 py-2.5 font-medium text-white transition hover:bg-teal-700 disabled:opacity-60";

export function LoginForm() {
  const [state, action, pending] = useActionState(agentLogin, null);

  return (
    <form action={action} className="flex flex-col gap-4">
      <label className="flex flex-col gap-1.5 text-sm font-medium text-slate-700">
        Email
        <input
          type="email"
          name="email"
          required
          autoFocus
          autoComplete="email"
          className={INPUT}
        />
      </label>
      <label className="flex flex-col gap-1.5 text-sm font-medium text-slate-700">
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
