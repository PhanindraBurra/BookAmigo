"use client";

import { useState } from "react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import {
  LayoutDashboard,
  Users,
  Wrench,
  ListChecks,
  CalendarCheck,
  Ticket,
  ShieldAlert,
  Banknote,
  Image,
  History,
  Activity,
  Menu,
  X,
} from "lucide-react";
import { Wordmark } from "@/components/Wordmark";
import { adminLogout } from "./actions";

const NAV_ITEMS = [
  { href: "/admin/dashboard", label: "Dashboard", icon: LayoutDashboard },
  { href: "/admin/activity", label: "Activity", icon: Activity },
  { href: "/admin/customers", label: "Customers", icon: Users },
  { href: "/admin/agents", label: "Agents", icon: Wrench },
  { href: "/admin/services", label: "Services", icon: ListChecks },
  { href: "/admin/bookings", label: "Bookings", icon: CalendarCheck },
  { href: "/admin/coupons", label: "Coupons", icon: Ticket },
  { href: "/admin/disputes", label: "Disputes", icon: ShieldAlert },
  { href: "/admin/payouts", label: "Payouts", icon: Banknote },
  { href: "/admin/content", label: "Content", icon: Image },
  { href: "/admin/audit-log", label: "Audit log", icon: History },
];

// Reviewers only approve professionals, so they get just that page.
const REVIEWER_NAV = NAV_ITEMS.filter((i) => i.href === "/admin/agents");

export function AdminChrome({
  email,
  reviewer = false,
  children,
}: {
  email: string;
  reviewer?: boolean;
  children: React.ReactNode;
}) {
  const pathname = usePathname();
  const [mobileNavOpen, setMobileNavOpen] = useState(false);
  const navItems = reviewer ? REVIEWER_NAV : NAV_ITEMS;

  return (
    <div className="flex flex-1 bg-[#FAF6EE]">
      <aside className="hidden w-56 shrink-0 flex-col border-r border-[#EDE4D3] bg-[#0B1739] text-[#FAF6EE] sm:flex">
        <div className="flex items-center gap-2 px-4 py-4">
          {/* eslint-disable-next-line @next/next/no-img-element */}
          <img src="/logo-icon.png" alt="BookAmigo" className="h-8 w-8 object-contain" />
          <span className="font-semibold text-[#FAF6EE]">
            <Wordmark suffix={reviewer ? "Admin" : "Super Admin"} />
          </span>
        </div>
        <nav className="flex flex-1 flex-col gap-0.5 px-2">
          {navItems.map(({ href, label, icon: Icon }) => {
            const active = pathname === href || pathname.startsWith(href + "/");
            return (
              <Link
                key={href}
                href={href}
                className={`flex items-center gap-2.5 rounded-lg px-3 py-2 text-sm font-medium ${
                  active ? "bg-[#F4B624] text-[#0B1739]" : "text-[#FAF6EE]/80 hover:bg-[#132352]"
                }`}
              >
                <Icon className="h-4 w-4" />
                {label}
              </Link>
            );
          })}
        </nav>
        <div className="border-t border-slate-100 px-4 py-3 text-xs text-slate-400">
          {email}
          <form action={adminLogout}>
            <button className="mt-1 font-medium text-[#FFD25A] hover:underline">Sign out</button>
          </form>
        </div>
      </aside>
        {mobileNavOpen && (
          <nav className="flex flex-col gap-1 border-b border-[#EDE4D3] bg-[#0B1739] px-3 py-2 sm:hidden">
            {navItems.map(({ href, label, icon: Icon }) => {
              const active = pathname === href || pathname.startsWith(href + "/");
              return (
                <Link
                  key={href}
                  href={href}
                  onClick={() => setMobileNavOpen(false)}
                  className={`flex items-center gap-2.5 rounded-lg px-3 py-2 text-sm font-medium ${
                    active ? "bg-[#F4B624] text-[#0B1739]" : "text-[#FAF6EE]/85 hover:bg-[#132352]"
                  }`}
                >
                  <Icon className="h-4 w-4" />
                  {label}
                </Link>
              );
            })}
          </nav>
        )}
            <button className="mt-1 font-medium text-slate-600 hover:underline">Sign out</button>
          </form>
        </div>
      </aside>

      <div className="flex flex-1 flex-col">
        <header className="flex items-center justify-between border-b border-[#132352] bg-[#0B1739] px-4 py-3 text-[#FAF6EE] sm:hidden">
          <div className="flex items-center gap-2">
            <button
              type="button"
              aria-label="Toggle admin navigation"
              onClick={() => setMobileNavOpen((prev) => !prev)}
              className="rounded p-1 text-[#FAF6EE] hover:bg-[#132352]"
            >
              {mobileNavOpen ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
            </button>
            <span className="font-semibold text-[#FAF6EE]">
              <Wordmark suffix={reviewer ? "Admin" : "Super Admin"} />
            </span>
          </div>
        <form action={adminLogout}>
            <button className="text-xs font-medium text-[#FFD25A] hover:underline">Sign out</button>
          </form>
        </header>
        {mobileNavOpen && (
          <nav className="flex flex-col gap-1 border-b border-[#EDE4D3] bg-[#0B1739] px-3 py-2 sm:hidden">
            {navItems.map(({ href, label, icon: Icon }) => {
              const active = pathname === href || pathname.startsWith(href + "/");
              return (
                <Link
                  key={href}
                  href={href}
                  onClick={() => setMobileNavOpen(false)}
                  className={`flex items-center gap-2.5 rounded-lg px-3 py-2 text-sm font-medium ${
                    active ? "bg-[#F4B624] text-[#0B1739]" : "text-[#FAF6EE]/85 hover:bg-[#132352]"
                  }`}
                >
                  <Icon className="h-4 w-4" />
                  {label}
                </Link>
              );
            })}
          </nav>
        )}
            <button className="text-xs font-medium text-slate-600 hover:underline">Sign out</button>
          </form>
        </header>
        <nav className="flex gap-1 overflow-x-auto border-b border-slate-200 bg-white px-2 py-2 sm:hidden">
          {navItems.map(({ href, label }) => (
            <Link
              key={href}
              href={href}
              className={`shrink-0 rounded-full px-3 py-1.5 text-xs font-medium ${
                pathname.startsWith(href) ? "bg-slate-900 text-white" : "bg-slate-100 text-slate-600"
              }`}
            >
              {label}
            </Link>
          ))}
        </nav>
        <main className="flex-1 p-4 sm:p-6">{children}</main>
      </div>
    </div>
  );
}
