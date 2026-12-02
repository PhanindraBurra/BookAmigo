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
  finishCustomerPhoneLogin,
  requestCustomerOtp,
  startCustomerPhoneLogin,
  verifyCustomerOtp,
} from "./actions";

// Real SMS OTP via Firebase when configured; otherwise the on-screen dev code.
const REAL_OTP = isFirebasePhoneAuthEnabled();

export function LoginForm() {
  const router = useRouter();
  const [pending, startTransition] = useTransition();
  const [step, setStep] = useState<"phone" | "otp">("phone");
  const [phone, setPhone] = useState(REAL_OTP ? "" : "9999999999");
  const [code, setCode] = useState(REAL_OTP ? "" : "1234");
  const [name, setName] = useState(REAL_OTP ? "" : "Test Customer");
  const [confirmation, setConfirmation] = useState<ConfirmationResult | null>(null);
  // A Firebase code can be confirmed only once, so keep the token for retries
  // (e.g. the server asks for a longer name).
  const [idToken, setIdToken] = useState<string | null>(null);
  const [userId, setUserId] = useState<string | null>(null);
  const [isNewUser, setIsNewUser] = useState(false);
  const [devCode, setDevCode] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  function submitPhone(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    startTransition(async () => {
      if (REAL_OTP) {
        const check = await startCustomerPhoneLogin(phone);
        if (!check.ok) {
          setError(check.error);
          return;
        }
        try {
          setConfirmation(await sendPhoneCode(check.phone));
        } catch (err) {
          setError(phoneAuthErrorMessage(err));
          return;
        }
        setIsNewUser(check.isNewUser);
        setIdToken(null);
        setCode("");
        setStep("otp");
        return;
      }

      const res = await requestCustomerOtp(phone);
      if (!res.ok) {
        setError(res.error);
        return;
      }
      setUserId(res.userId);
      setIsNewUser(res.isNewUser);
      setDevCode(res.devCode);
      setStep("otp");
    });
  }

  function submitOtp(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    startTransition(async () => {
      let res;
      if (REAL_OTP) {
        let token = idToken;
        if (!token) {
          if (!confirmation) return;
          try {
            token = await confirmPhoneCode(confirmation, code.trim());
          } catch (err) {
            setError(phoneAuthErrorMessage(err));
            return;
          }
          setIdToken(token);
        }
        res = await finishCustomerPhoneLogin({ idToken: token, name });
      } else {
        if (!userId) return;
        res = await verifyCustomerOtp({ userId, code, name });
      }
      if (!res.ok) {
        setError(res.error);
        return;
      }
      router.push("/customer/home");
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
            className="rounded-lg border border-slate-300 px-3 py-2.5 text-base outline-none focus:border-teal-500 focus:ring-1 focus:ring-teal-500"
          />
        </label>
        {error && <p className="text-sm text-rose-600">{error}</p>}
        <button
          type="submit"
          disabled={pending}
          className="rounded-lg bg-teal-600 px-4 py-2.5 font-medium text-white transition hover:bg-teal-700 disabled:opacity-60"
        >
          {pending ? "Sending code..." : "Send OTP"}
        </button>
        <p className="text-center text-xs text-slate-400">
          Or{" "}
          <a href="/customer/login/email" className="text-teal-600 hover:underline">
            sign in with email
          </a>{" "}
          instead
        </p>
      </form>
    );
  }

  return (
    <form onSubmit={submitOtp} className="flex flex-col gap-4">
      {devCode && (
        <div className="rounded-lg bg-amber-50 px-3 py-2 text-sm text-amber-800">
          Dev mode &mdash; no SMS gateway configured. Your OTP is{" "}
          <span className="font-mono font-bold">{devCode}</span>.
        </div>
      )}
      {REAL_OTP && (
        <p className="text-sm text-slate-500">We sent a 6-digit code by SMS to {phone}.</p>
      )}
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
          className="rounded-lg border border-slate-300 px-3 py-2.5 text-base tracking-widest outline-none focus:border-teal-500 focus:ring-1 focus:ring-teal-500"
        />
      </label>
      {isNewUser && (
        <label className="flex flex-col gap-1.5 text-sm font-medium text-slate-700">
          Your name
          <input
            type="text"
            required
            minLength={2}
            placeholder="Full name"
            value={name}
            onChange={(e) => setName(e.target.value)}
            className="rounded-lg border border-slate-300 px-3 py-2.5 text-base outline-none focus:border-teal-500 focus:ring-1 focus:ring-teal-500"
          />
        </label>
      )}
      {error && <p className="text-sm text-rose-600">{error}</p>}
      <button
        type="submit"
        disabled={pending}
        className="rounded-lg bg-teal-600 px-4 py-2.5 font-medium text-white transition hover:bg-teal-700 disabled:opacity-60"
      >
        {pending ? "Verifying..." : isNewUser ? "Create account" : "Verify & continue"}
      </button>
      <button
        type="button"
        onClick={() => setStep("phone")}
        className="text-center text-sm text-slate-500 hover:underline"
      >
        Change phone number
      </button>
    </form>
  );
}
