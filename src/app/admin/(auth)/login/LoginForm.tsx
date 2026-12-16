"use client";

import { useActionState, useState } from "react";
import { Eye, EyeOff, LockKeyhole, Mail } from "lucide-react";
import { adminLogin } from "./actions";

const INPUT =
  "rounded-xl border border-[#EDE4D3] bg-[#FAF6EE] px-3.5 py-3 text-base text-[#0B1739] outline-none transition placeholder:text-slate-400 focus:border-[#F4B624] focus:ring-2 focus:ring-[#FFD25A]/40";
const BUTTON =
  "rounded-xl bg-[#0B1739] px-4 py-3 font-semibold text-[#FAF6EE] transition hover:bg-[#132352] disabled:opacity-60";

export function SuperAdminForm() {
  const [state, action, pending] = useActionState(adminLogin, null);
  const [showPassword, setShowPassword] = useState(false);

  return (
    <form action={action} className="flex flex-col gap-4">
      <label className="flex flex-col gap-1.5 text-sm font-semibold text-[#0B1739]">
        Email
        <div className="relative">
          <Mail aria-hidden="true" className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-[#132352]/60" />
          <input type="email" name="email" required autoFocus autoComplete="username" className={`${INPUT} w-full pl-10`} />
        </div>
      </label>
      <label className="flex flex-col gap-1.5 text-sm font-semibold text-[#0B1739]">
        Password
        <div className="relative">
          <LockKeyhole aria-hidden="true" className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-[#132352]/60" />
          <input type={showPassword ? "text" : "password"} name="password" required autoComplete="current-password" className={`${INPUT} w-full pl-10 pr-11`} />
          <button type="button" aria-label={showPassword ? "Hide password" : "Show password"} onClick={() => setShowPassword((value) => !value)} className="absolute right-3 top-1/2 -translate-y-1/2 rounded-md p-1 text-[#132352]/70 hover:bg-[#EDE4D3] hover:text-[#0B1739]">
            {showPassword ? <EyeOff aria-hidden="true" className="h-4 w-4" /> : <Eye aria-hidden="true" className="h-4 w-4" />}
          </button>
        </div>
      </label>
      {state?.error && <p className="text-sm text-rose-600">{state.error}</p>}
      <button type="submit" disabled={pending} className={BUTTON}>
        {pending ? "Signing in..." : "Sign in"}
      </button>
    </form>
  );
}
