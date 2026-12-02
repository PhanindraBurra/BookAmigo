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
  finishAgentPhoneLogin,
  requestAgentOtp,
  startAgentPhoneLogin,
  verifyAgentOtp,
} from "./actions";

// Real SMS OTP via Firebase when configured; otherwise the on-screen dev code.
const REAL_OTP = isFirebasePhoneAuthEnabled();

interface Category {
  id: string;
  name: string;
}

export function LoginForm() {
  const router = useRouter();
  const [pending, startTransition] = useTransition();
  const [step, setStep] = useState<"phone" | "otp">("phone");
  const [phone, setPhone] = useState(REAL_OTP ? "" : "9801000001");
  const [code, setCode] = useState(REAL_OTP ? "" : "1234");
  const [confirmation, setConfirmation] = useState<ConfirmationResult | null>(null);
  // A Firebase code can be confirmed only once, so keep the token for retries
  // (e.g. the server rejects a signup field).
  const [idToken, setIdToken] = useState<string | null>(null);
  const [userId, setUserId] = useState<string | null>(null);
  const [isNewUser, setIsNewUser] = useState(false);
  const [devCode, setDevCode] = useState<string | null>(null);
  const [categories, setCategories] = useState<Category[]>([]);
  const [error, setError] = useState<string | null>(null);

  const [name, setName] = useState("");
  const [serviceId, setServiceId] = useState("");
  const [hourlyRate, setHourlyRate] = useState("300");
  const [serviceArea, setServiceArea] = useState("");
  const [experienceYears, setExperienceYears] = useState("2");
  const [bio, setBio] = useState("");
  const [languages, setLanguages] = useState("English, Hindi");

  function submitPhone(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    startTransition(async () => {
      if (REAL_OTP) {
        const check = await startAgentPhoneLogin(phone);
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
        setCategories(check.categories);
        if (check.categories[0]) setServiceId(check.categories[0].id);
        setIdToken(null);
        setCode("");
        setStep("otp");
        return;
      }

      const res = await requestAgentOtp(phone);
      if (!res.ok) {
        setError(res.error);
        return;
      }
      setUserId(res.userId);
      setIsNewUser(res.isNewUser);
      setDevCode(res.devCode);
      setCategories(res.categories);
      if (res.categories[0]) setServiceId(res.categories[0].id);
      setStep("otp");
    });
  }

  function submitOtp(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    const signup = { name, serviceId, hourlyRate, serviceArea, experienceYears, bio, languages };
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
        res = await finishAgentPhoneLogin({ idToken: token, ...signup });
      } else {
        if (!userId) return;
        res = await verifyAgentOtp({ userId, code, ...signup });
      }
      if (!res.ok) {
        setError(res.error);
        return;
      }
      router.push("/agent/dashboard");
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
        <div className="flex flex-col gap-3 rounded-lg border border-slate-200 p-3">
          <p className="text-xs font-medium text-slate-500">Complete your agent profile</p>
          <input
            required
            placeholder="Full name"
            value={name}
            onChange={(e) => setName(e.target.value)}
            className="rounded-lg border border-slate-300 px-3 py-2 text-sm outline-none focus:border-teal-500"
          />
          <select
            value={serviceId}
            onChange={(e) => setServiceId(e.target.value)}
            className="rounded-lg border border-slate-300 px-3 py-2 text-sm outline-none focus:border-teal-500"
          >
            {categories.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name}
              </option>
            ))}
          </select>
          <div className="grid grid-cols-2 gap-2">
            <input
              type="number"
              min={50}
              placeholder="Hourly rate (Rs)"
              value={hourlyRate}
              onChange={(e) => setHourlyRate(e.target.value)}
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm outline-none focus:border-teal-500"
            />
            <input
              type="number"
              min={0}
              placeholder="Years experience"
              value={experienceYears}
              onChange={(e) => setExperienceYears(e.target.value)}
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm outline-none focus:border-teal-500"
            />
          </div>
          <input
            placeholder="Service area (e.g. Bengaluru)"
            value={serviceArea}
            onChange={(e) => setServiceArea(e.target.value)}
            className="rounded-lg border border-slate-300 px-3 py-2 text-sm outline-none focus:border-teal-500"
          />
          <input
            placeholder="Languages (comma-separated)"
            value={languages}
            onChange={(e) => setLanguages(e.target.value)}
            className="rounded-lg border border-slate-300 px-3 py-2 text-sm outline-none focus:border-teal-500"
          />
          <textarea
            placeholder="Short bio"
            value={bio}
            onChange={(e) => setBio(e.target.value)}
            rows={2}
            className="rounded-lg border border-slate-300 px-3 py-2 text-sm outline-none focus:border-teal-500"
          />
          <p className="text-xs text-slate-400">
            Verification is reviewed by our operations team after signup. You can browse your
            dashboard immediately, but customers will only see you once approved.
          </p>
        </div>
      )}

      {error && <p className="text-sm text-rose-600">{error}</p>}
      <button
        type="submit"
        disabled={pending}
        className="rounded-lg bg-teal-600 px-4 py-2.5 font-medium text-white transition hover:bg-teal-700 disabled:opacity-60"
      >
        {pending ? "Verifying..." : isNewUser ? "Create agent account" : "Verify & continue"}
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
