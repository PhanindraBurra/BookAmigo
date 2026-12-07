import { Wordmark } from "@/components/Wordmark";
import { SuperAdminForm } from "./LoginForm";

export default async function AdminLoginPage() {
  const superAdmin = false;

  return (
    <div className="flex flex-1 flex-col items-center justify-center bg-slate-100 px-6 py-12">
      <div className="w-full max-w-sm">
        <div className="mb-8 text-center">
          {/* eslint-disable-next-line @next/next/no-img-element */}
          <img src="/logo-icon.png" alt="BookAmigo" className="mx-auto h-12 w-12 object-contain" />
          <h1 className="mt-2 text-2xl font-bold text-slate-900">{superAdmin ? "Super admin" : "Admin"}</h1>
          <p className="mt-1 text-sm text-slate-500">
            <Wordmark /> {superAdmin ? "super admin sign in" : "admin sign in"}
          </p>
        </div>
        <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
          <SuperAdminForm />
        </div>
      </div>
    </div>
  );
}
