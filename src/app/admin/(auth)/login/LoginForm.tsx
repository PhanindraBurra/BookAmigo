"use client";

import { useState, useTransition } from "react";
import { useRouter } from "next/navigation";
import { isFirebasePhoneAuthEnabled } from "@/lib/firebaseConfig";
import {
  confirmPhoneCode,
  phoneAuthErrorMessage,
  sendPhoneCode,
  type ConfirmationResult,
} from "@/lib/firebasePhoneAuth";
import {
  adminLogin,
  finishReviewerPhoneLogin,
  requestReviewerOtp,
  startReviewerPhoneLogin,
  verifyReviewerOtp,
} from "./actions";

// Real SMS OTP via Firebase when configured; otherwise the on-screen dev code.
const REAL_OTP = isFirebasePhoneAuthEnabled();

const INPUT =
  "rounded-lg border border-slate-300 px-3 py-2.5 text-base outline-none focus:border-slate-500";
const BUTTON =
  "rounded-lg bg-slate-900 px-4 py-2.5 font-medium text-white transition hover:bg-slate-800 disabled:opacity-60";

// Super admin: email or mobile number + password. Only rendered on the secret
// sign-in link, whose key must also accompany the sign-in itself.
export function SuperAdminForm({ loginKey }: { loginKey: string }) {
  const router = useRouter();
  const [pending, startTransition] = useTransition();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);

  function submit(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    startTransition(async () => {
      const res = await adminLogin(loginKey, email, password);
      if (!res.ok) {
        setError(res.error);
        return;
      }
      router.push("/admin/dashboard");
      router.refresh();
    });
  }

  return (
    <form onSubmit={submit} className="flex flex-col gap-4">
      <label className="flex flex-col gap-1.5 text-sm font-medium text-slate-700">
        Email or mobile number
        <input
          type="text"
          required
          autoFocus
          autoComplete="username"
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          className={INPUT}
        />
      </label>
      <label className="flex flex-col gap-1.5 text-sm font-medium text-slate-700">
        Password
        <input type="password" required value={password} onChange={(e) => setPassword(e.target.value)} className={INPUT} />
      </label>
      {error && <p className="text-sm text-rose-600">{error}</p>}
      <button type="submit" disabled={pending} className={BUTTON}>
        {pending ? "Signing in..." : "Sign in"}
      </button>
    </form>
  );
}

// Admin (UserRole.REVIEWER): mobile number + SMS code.
export function ReviewerPhoneForm() {
  const router = useRouter();
  const [pending, startTransition] = useTransition();
  const [step, setStep] = useState<"phone" | "otp">("phone");
  const [phone, setPhone] = useState("");
  const [code, setCode] = useState("");
  const [confirmation, setConfirmation] = useState<ConfirmationResult | null>(null);
  const [userId, setUserId] = useState<string | null>(null);
  const [devCode, setDevCode] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  function submitPhone(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    startTransition(async () => {
      if (REAL_OTP) {
        const check = await startReviewerPhoneLogin(phone);
        if (!check.ok) return setError(check.error);
        try {
          setConfirmation(await sendPhoneCode(check.phone));
        } catch (err) {
          return setError(phoneAuthErrorMessage(err));
        }
      } else {
        const res = await requestReviewerOtp(phone);
        if (!res.ok) return setError(res.error);
        setUserId(res.userId);
        setDevCode(res.devCode);
      }
      setCode("");
      setStep("otp");
    });
  }

  function submitOtp(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    startTransition(async () => {
      let res;
      if (REAL_OTP) {
        if (!confirmation) return;
        let token: string;
        try {
          token = await confirmPhoneCode(confirmation, code.trim());
        } catch (err) {
          return setError(phoneAuthErrorMessage(err));
        }
        res = await finishReviewerPhoneLogin(token);
      } else {
        if (!userId) return;
        res = await verifyReviewerOtp(userId, code.trim());
      }
      if (!res.ok) return setError(res.error);
      router.push("/admin/agents");
      router.refresh();
    });
  }

  if (step === "phone") {
    return (
      <form onSubmit={submitPhone} className="flex flex-col gap-4">
        <label className="flex flex-col gap-1.5 text-sm font-medium text-slate-700">
          Mobile number
          <input
            type="tel"
            required
            autoFocus
            placeholder="98765 43210"
            value={phone}
            onChange={(e) => setPhone(e.target.value)}
            className={INPUT}
          />
        </label>
        {error && <p className="text-sm text-rose-600">{error}</p>}
        <button type="submit" disabled={pending} className={BUTTON}>
          {pending ? "Sending code..." : "Send OTP"}
        </button>
      </form>
    );
  }

  return (
    <form onSubmit={submitOtp} className="flex flex-col gap-4">
      {devCode && (
        <div className="rounded-lg bg-amber-50 px-3 py-2 text-sm text-amber-800">
          Dev mode &mdash; your OTP is <span className="font-mono font-bold">{devCode}</span>.
        </div>
      )}
      {REAL_OTP && <p className="text-sm text-slate-500">We sent a 6-digit code by SMS to {phone}.</p>}
      <label className="flex flex-col gap-1.5 text-sm font-medium text-slate-700">
        Enter OTP
        <input
          type="text"
          required
          autoFocus
          inputMode="numeric"
          autoComplete="one-time-code"
          maxLength={REAL_OTP ? 6 : 4}
          value={code}
          onChange={(e) => setCode(e.target.value)}
          className={`${INPUT} tracking-widest`}
        />
      </label>
      {error && <p className="text-sm text-rose-600">{error}</p>}
      <button type="submit" disabled={pending} className={BUTTON}>
        {pending ? "Verifying..." : "Verify & continue"}
      </button>
      <button type="button" onClick={() => setStep("phone")} className="text-center text-sm text-slate-500 hover:underline">
        Change phone number
      </button>
    </form>
  );
}
