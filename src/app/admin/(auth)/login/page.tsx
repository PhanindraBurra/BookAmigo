import { Wordmark } from "@/components/Wordmark";
import { SuperAdminForm } from "./LoginForm";

export default async function AdminLoginPage() {
  const superAdmin = false;

  return (
    <div className="flex min-h-full flex-1 bg-[#FAF6EE]">
      <section className="relative hidden min-h-full flex-1 flex-col justify-between overflow-hidden bg-[#0B1739] p-10 text-[#FAF6EE] lg:flex">
        {/* Approved Rajahmundry bridge artwork reused from the mobile authentication design. */}
        {/* eslint-disable-next-line @next/next/no-img-element */}
        <img src="/rajahmundry_bridge_hero.jpg" alt="Rajahmundry bridge at sunset" className="absolute inset-0 h-full w-full object-cover" />
        <div className="absolute inset-0 bg-gradient-to-t from-[#0B1739]/95 via-[#0B1739]/55 to-[#0B1739]/20" />
        <div className="relative z-10">
          {/* eslint-disable-next-line @next/next/no-img-element */}
          <img src="/logo-full.png" alt="BookAmigo" className="h-12 w-auto object-contain object-left" />
          <p className="mt-16 max-w-md text-sm font-semibold uppercase tracking-[0.22em] text-[#FFD25A]">Operations workspace</p>
          <h2 className="mt-4 max-w-xl text-5xl font-semibold leading-[1.08] tracking-tight">Keep every home service moving beautifully.</h2>
          <p className="mt-6 max-w-lg text-base leading-7 text-[#EDE4D3]/75">A focused view of customers, professionals, bookings and service quality across Rajahmundry.</p>
        </div>
        <p className="relative z-10 text-sm text-[#EDE4D3]/75">Secure administrator access · Rajahmundry · BookAmigo</p>
      </section>
      <section className="flex w-full items-center justify-center px-6 py-12 lg:w-[520px] lg:px-14">
        <div className="w-full max-w-sm">
          <div className="mb-8">
            {/* eslint-disable-next-line @next/next/no-img-element */}
            <img src="/logo-icon.png" alt="BookAmigo" className="h-11 w-11 object-contain lg:hidden" />
            <p className="mt-6 text-xs font-semibold uppercase tracking-[0.2em] text-[#9B6A00]">{superAdmin ? "Super admin" : "Admin"} portal</p>
            <h1 className="mt-2 text-3xl font-semibold tracking-tight text-[#0B1739]">Welcome back</h1>
            <p className="mt-2 text-sm leading-6 text-slate-500">Sign in to manage BookAmigo operations.</p>
          </div>
          <div className="rounded-3xl border border-[#EDE4D3] bg-white p-7 shadow-[0_18px_50px_rgba(11,23,57,0.08)]">
            <SuperAdminForm />
          </div>
          <p className="mt-6 text-center text-xs text-slate-400"><Wordmark /> administrator access only</p>
        </div>
      </section>
    </div>
  );
}
