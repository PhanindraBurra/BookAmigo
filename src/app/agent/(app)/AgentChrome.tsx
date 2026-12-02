"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { LayoutGrid, Briefcase, Wallet, UserRound } from "lucide-react";
import { Wordmark } from "@/components/Wordmark";

const NAV_ITEMS = [
  { href: "/agent/dashboard", label: "Dashboard", icon: LayoutGrid },
  { href: "/agent/jobs", label: "Jobs", icon: Briefcase },
  { href: "/agent/earnings", label: "Earnings", icon: Wallet },
  { href: "/agent/profile", label: "Profile", icon: UserRound },
];

export function AgentChrome({
  name,
  verificationStatus,
  children,
}: {
  name: string;
  verificationStatus: string;
  children: React.ReactNode;
}) {
  const pathname = usePathname();

  return (
    <div className="flex flex-1 flex-col bg-slate-50">
      <header className="sticky top-0 z-10 flex items-center justify-between border-b border-slate-200 bg-white px-4 py-3">
        <Link href="/agent/dashboard" className="flex items-center gap-2">
          {/* eslint-disable-next-line @next/next/no-img-element */}
          <img src="/logo-icon.png" alt="BookAmigo" className="h-8 w-8 object-contain" />
          <span className="font-semibold text-slate-900">
            <Wordmark suffix="Agent" />
          </span>
        </Link>
        <Link
          href="/agent/profile"
          className="flex h-8 w-8 items-center justify-center rounded-full bg-slate-200 text-xs font-semibold text-slate-700"
          title={name}
        >
          {name.slice(0, 1).toUpperCase()}
        </Link>
      </header>

      {verificationStatus !== "APPROVED" && (
        <div
          className={`px-4 py-2 text-center text-xs font-medium ${
            verificationStatus === "REJECTED"
              ? "bg-rose-50 text-rose-700"
              : "bg-amber-50 text-amber-700"
          }`}
        >
          {verificationStatus === "REJECTED"
            ? "Your verification was rejected. Contact support for details."
            : "Your account is pending verification. You'll appear to customers once approved."}
        </div>
      )}

      <main className="mx-auto w-full max-w-3xl flex-1 px-4 pb-20 pt-4">{children}</main>

      <nav className="fixed bottom-0 left-0 right-0 z-10 border-t border-slate-200 bg-white">
        <div className="mx-auto flex max-w-3xl items-center justify-around">
          {NAV_ITEMS.map(({ href, label, icon: Icon }) => {
            const active = pathname === href || pathname.startsWith(href + "/");
            return (
              <Link
                key={href}
                href={href}
                className={`flex flex-1 flex-col items-center gap-0.5 py-2.5 text-xs ${
                  active ? "text-teal-600" : "text-slate-400"
                }`}
              >
                <Icon className="h-5 w-5" />
                {label}
              </Link>
            );
          })}
        </div>
      </nav>
    </div>
  );
}
