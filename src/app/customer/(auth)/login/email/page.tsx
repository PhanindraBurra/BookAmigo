import Link from "next/link";
import { EmailLoginForm } from "./EmailLoginForm";

export default function CustomerEmailLoginPage() {
  return (
    <div className="flex flex-1 flex-col items-center justify-center bg-slate-50 px-6 py-12">
      <div className="w-full max-w-sm">
        <div className="mb-8 text-center">
          <Link href="/customer/login" className="text-sm text-slate-400 hover:text-slate-600">
            &larr; Back
          </Link>
          <h1 className="mt-2 text-2xl font-bold text-slate-900">Sign in with email</h1>
          <p className="mt-1 text-sm text-slate-500">
            New here? Just fill in your name and we&apos;ll create an account.
          </p>
        </div>
        <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
          <EmailLoginForm />
        </div>
      </div>
    </div>
  );
}
