"use client";

import { useState, useTransition } from "react";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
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
  Award,
  Briefcase,
  Menu,
  X,
  ChevronLeft,
  ChevronRight,
} from "lucide-react";
import { adminLogout } from "./actions";

const NAV_ITEMS = [
  { href: "/admin/dashboard", label: "Dashboard", icon: LayoutDashboard, superAdminOnly: false },
  { href: "/admin/activity", label: "Activity", icon: Activity, superAdminOnly: false },
  { href: "/admin/customers", label: "Customers", icon: Users, superAdminOnly: false },
  { href: "/admin/agents", label: "Agents", icon: Wrench, superAdminOnly: false },
  { href: "/admin/work-type-requests", label: "Work Types", icon: Briefcase, superAdminOnly: true },
  { href: "/admin/services", label: "Services", icon: ListChecks, superAdminOnly: false },
  { href: "/admin/bookings", label: "Bookings", icon: CalendarCheck, superAdminOnly: false },
  { href: "/admin/coupons", label: "Coupons", icon: Ticket, superAdminOnly: false },
  { href: "/admin/disputes", label: "Disputes", icon: ShieldAlert, superAdminOnly: false },
  { href: "/admin/payouts", label: "Payouts", icon: Banknote, superAdminOnly: false },
  { href: "/admin/rewards", label: "Top-Rated & Rewards", icon: Award, superAdminOnly: true },
  { href: "/admin/content", label: "Content", icon: Image, superAdminOnly: false },
  { href: "/admin/audit-log", label: "Audit log", icon: History, superAdminOnly: false },
];

const NAV_GROUPS = [
  { label: "Overview", hrefs: ["/admin/dashboard", "/admin/activity"] },
  { label: "Marketplace", hrefs: ["/admin/customers", "/admin/agents", "/admin/work-type-requests", "/admin/services", "/admin/bookings"] },
  { label: "Finance & care", hrefs: ["/admin/coupons", "/admin/disputes", "/admin/payouts", "/admin/rewards", "/admin/content", "/admin/audit-log"] },
];

// Reviewers only approve professionals, so they get just that page.
const REVIEWER_NAV = NAV_ITEMS.filter((i) => i.href === "/admin/agents");

export function AdminChrome({
  email,
  reviewer = false,
  superAdmin = false,
  children,
}: {
  email: string;
  reviewer?: boolean;
  superAdmin?: boolean;
  children: React.ReactNode;
}) {
  const pathname = usePathname();
  const router = useRouter();
  const [isPending, startTransition] = useTransition();
  const [pendingHref, setPendingHref] = useState<string | null>(null);
  const [mobileNavOpen, setMobileNavOpen] = useState(false);
  const [collapsed, setCollapsed] = useState(false);
  const navItems = reviewer
    ? REVIEWER_NAV
    : NAV_ITEMS.filter((item) => !item.superAdminOnly || superAdmin);

  function navigateTo(e: React.MouseEvent, href: string) {
    if (e.metaKey || e.ctrlKey || e.shiftKey || e.altKey) return;
    e.preventDefault();
    setMobileNavOpen(false);
    setPendingHref(href);
    startTransition(() => {
      router.push(href);
    });
  }

  return (
    <div className="flex flex-1 bg-[#FAF6EE]">
      <aside className={`hidden shrink-0 flex-col border-r border-[#EDE4D3] bg-[#0B1739] text-[#FAF6EE] transition-[width] duration-200 sm:flex ${collapsed ? "w-[76px]" : "w-60"}`}>
        <div className="flex items-center gap-2 px-4 py-4">
          {/* eslint-disable-next-line @next/next/no-img-element */}
          <img src={collapsed ? "/logo-icon.png" : "/logo-full.png"} alt="BookAmigo" className={collapsed ? "h-8 w-8 object-contain" : "h-9 w-auto max-w-[150px] object-contain object-left"} />
          <button type="button" aria-label={collapsed ? "Expand admin sidebar" : "Collapse admin sidebar"} onClick={() => setCollapsed((value) => !value)} className="ml-auto rounded-lg p-2 text-[#FFD25A] hover:bg-[#132352]">
            {collapsed ? <ChevronRight className="h-4 w-4" /> : <ChevronLeft className="h-4 w-4" />}
          </button>
        </div>
        <nav className="flex flex-1 flex-col gap-0.5 px-2">
          {navItems.map(({ href, label, icon: Icon }, index) => {
            const active = pathname === href || pathname.startsWith(href + "/");
            const group = NAV_GROUPS.find((candidate) => candidate.hrefs.includes(href));
            const previous = index > 0 ? navItems[index - 1] : undefined;
            return (
              <div key={href}>
                {!collapsed && group && (!previous || !group.hrefs.includes(previous.href)) && <p className="px-3 pb-1 pt-4 text-[10px] font-semibold uppercase tracking-[0.18em] text-[#EDE4D3]/45">{group.label}</p>}
                <Link
                  href={href}
                  onClick={(e) => navigateTo(e, href)}
                  title={collapsed ? label : undefined}
                  className={`flex items-center gap-2.5 rounded-xl px-3 py-2.5 text-sm font-medium transition ${collapsed ? "justify-center" : ""} ${
                    active ? "bg-[#F4B624] text-[#0B1739] shadow-[0_6px_18px_rgba(244,182,36,0.18)]" : "text-[#FAF6EE]/80 hover:bg-[#132352]"
                  }`}
                >
                  <Icon className="h-4 w-4" />
                  {!collapsed && <span className="flex-1 truncate">{label}</span>}
                  {!collapsed && isPending && pendingHref === href && (
                    <span className="h-3 w-3 animate-spin rounded-full border-2 border-[#FFD25A] border-t-transparent" />
                  )}
                </Link>
              </div>
            );
          })}
        </nav>
        <div className="border-t border-slate-100 px-4 py-3 text-xs text-slate-400">
          {!collapsed && email}
          <form action={adminLogout}>
            <button className="mt-1 font-medium text-[#FFD25A] hover:underline">Sign out</button>
          </form>
        </div>
      </aside>
      <div className="flex min-w-0 flex-1 flex-col">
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
            {/* eslint-disable-next-line @next/next/no-img-element */}
            <img src="/logo-full.png" alt="BookAmigo" className="h-8 w-auto max-w-[145px] object-contain object-left" />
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
                  onClick={(e) => navigateTo(e, href)}
                  className={`flex items-center gap-2.5 rounded-lg px-3 py-2 text-sm font-medium ${
                    active ? "bg-[#F4B624] text-[#0B1739]" : "text-[#FAF6EE]/85 hover:bg-[#132352]"
                  }`}
                >
                  <Icon className="h-4 w-4" />
                  <span className="flex-1">{label}</span>
                  {isPending && pendingHref === href && (
                    <span className="h-3 w-3 animate-spin rounded-full border-2 border-[#FFD25A] border-t-transparent" />
                  )}
                </Link>
              );
            })}
          </nav>
        )}
        <header className="hidden items-center justify-between border-b border-[#EDE4D3] bg-[#FAF6EE] px-6 py-3 sm:flex">
          <div>
            <p className="text-[10px] font-semibold uppercase tracking-[0.18em] text-[#9B6A00]">BookAmigo operations</p>
            <p className="mt-1 text-sm font-semibold text-[#0B1739]">{NAV_ITEMS.find((item) => pathname === item.href || pathname.startsWith(item.href + "/"))?.label ?? "Workspace"}</p>
          </div>
          <div className="flex items-center gap-3 text-right">
            <div>
              <p className="text-xs font-semibold text-[#0B1739]">
                {reviewer ? "Reviewer" : superAdmin ? "Super Admin" : "Administrator"}
              </p>
              <p className="text-[11px] text-slate-500">{email}</p>
            </div>
            <div className="flex h-9 w-9 items-center justify-center rounded-full bg-[#0B1739] text-sm font-semibold text-[#FFD25A]">{(email[0] ?? "A").toUpperCase()}</div>
          </div>
        </header>
        <main className="min-w-0 flex-1 overflow-x-clip p-4 sm:p-6">{children}</main>
      </div>
    </div>
  );
}
