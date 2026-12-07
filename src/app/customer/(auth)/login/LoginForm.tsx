"use client";

import { useActionState, useState } from "react";
import { emailAuth } from "./actions";

const INPUT =
  "w-full rounded-lg border border-slate-300 px-3 py-2.5 text-base outline-none focus:border-teal-500";
const BUTTON =
  "w-full rounded-lg bg-teal-600 px-4 py-2.5 font-medium text-white transition hover:bg-teal-700 disabled:opacity-60";

export function LoginForm() {
  const [mode, setMode] = useState<"login" | "register">("login");
  const [state, action, pending] = useActionState(emailAuth, null);

  return (
    <form action={action} className="flex flex-col gap-4">
      <input type="hidden" name="mode" value={mode} />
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
          autoComplete={mode === "login" ? "current-password" : "new-password"}
          className={INPUT}
        />
      </label>
      {state?.error && <p className="text-sm text-rose-600">{state.error}</p>}
      <button type="submit" disabled={pending} className={BUTTON}>
        {pending ? "Please wait..." : mode === "login" ? "Sign in" : "Create account"}
      </button>
      <button
        type="button"
        onClick={() => setMode(mode === "login" ? "register" : "login")}
        className="text-xs font-medium text-teal-600 hover:underline"
      >
        {mode === "login" ? "New to BookAmigo? Create an account" : "Already have an account? Sign in"}
      </button>
    </form>
  );
}
