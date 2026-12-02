import Link from "next/link";
import { Wordmark } from "@/components/Wordmark";
import { LoginForm } from "./LoginForm";

export default function CustomerLoginPage() {
  return (
    <div className="flex flex-1 flex-col items-center justify-center bg-slate-50 px-6 py-12">
      <div className="w-full max-w-sm">
        <div className="mb-8 text-center">
          <Link href="/" className="text-sm text-slate-400 hover:text-slate-600">
            &larr; Back
          </Link>
          {/* eslint-disable-next-line @next/next/no-img-element */}
          <img src="/logo-icon.png" alt="BookAmigo" className="mx-auto mt-3 h-12 w-12 object-contain" />
          <h1 className="mt-2 text-2xl font-bold text-slate-900">
            Welcome to <Wordmark />
          </h1>
          <p className="mt-1 text-sm text-slate-500">
            Sign in or create your customer account
          </p>
        </div>
        <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
          <LoginForm />
        </div>
      </div>
    </div>
  );
}
