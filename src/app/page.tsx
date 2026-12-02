import Link from "next/link";
import { Wrench, UserRound } from "lucide-react";
import { Wordmark } from "@/components/Wordmark";
import { SiteFooter } from "@/components/SiteFooter";

export default function Home() {
  return (
    <div className="flex flex-1 flex-col bg-gradient-to-b from-teal-50 to-white">
      <main className="mx-auto flex w-full max-w-3xl flex-1 flex-col items-center justify-center px-6 py-16 text-center">
        {/* eslint-disable-next-line @next/next/no-img-element */}
        <img src="/logo-icon.png" alt="BookAmigo" className="mb-6 h-20 w-20 object-contain" />
        <h1 className="text-4xl font-bold tracking-tight text-slate-900">
          <Wordmark />
        </h1>
        <p className="mt-1 text-base font-semibold text-teal-600">
          Book with confidence. Connect with people. Create opportunity.
        </p>
        <p className="mt-3 max-w-md text-lg text-slate-600">
          Find, compare and book verified nearby professionals for home and
          lifestyle services &mdash; on an hourly basis.
        </p>

        <div className="mt-10 grid w-full max-w-md gap-4 sm:grid-cols-2">
          <Link
            href="/customer/login"
            className="group flex flex-col items-center gap-3 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm transition hover:border-teal-400 hover:shadow-md"
          >
            <UserRound className="h-8 w-8 text-teal-600" />
            <span className="font-semibold text-slate-900">I need a service</span>
            <span className="text-sm text-slate-500">Continue as customer</span>
          </Link>
          <Link
            href="/agent/login"
            className="group flex flex-col items-center gap-3 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm transition hover:border-teal-400 hover:shadow-md"
          >
            <Wrench className="h-8 w-8 text-teal-600" />
            <span className="font-semibold text-slate-900">I provide a service</span>
            <span className="text-sm text-slate-500">Continue as agent</span>
          </Link>
        </div>

        <Link
          href="/services"
          className="mt-6 text-sm font-medium text-teal-700 underline hover:text-teal-800"
        >
          See all services &amp; prices
        </Link>
      </main>
      <SiteFooter />
    </div>
  );
}
