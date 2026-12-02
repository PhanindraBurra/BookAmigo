"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { Home, CalendarCheck, Bell, UserRound } from "lucide-react";
import { Wordmark } from "@/components/Wordmark";
import { LocationSwitcher, type LocationOption } from "./LocationSwitcher";

const NAV_ITEMS = [
  { href: "/customer/home", label: "Home", icon: Home },
  { href: "/customer/bookings", label: "Bookings", icon: CalendarCheck },
  { href: "/customer/notifications", label: "Alerts", icon: Bell },
  { href: "/customer/profile", label: "Profile", icon: UserRound },
];

export function CustomerChrome({
  name,
  locations,
  currentLocationId,
  children,
}: {
  name: string;
  locations: LocationOption[];
  currentLocationId: string | null;
  children: React.ReactNode;
}) {
  const pathname = usePathname();

  return (
    <div className="flex flex-1 flex-col bg-slate-50">
      <header className="sticky top-0 z-[1100] flex items-center justify-between gap-2 border-b border-slate-200 bg-white px-4 py-3">
        <Link href="/customer/home" className="flex shrink-0 items-center gap-2">
          {/* eslint-disable-next-line @next/next/no-img-element */}
          <img src="/logo-icon.png" alt="BookAmigo" className="h-8 w-8 object-contain" />
          <span className="hidden font-semibold text-slate-900 sm:inline">
            <Wordmark />
          </span>
        </Link>
        <LocationSwitcher options={locations} currentId={currentLocationId} />
        <Link
          href="/customer/profile"
          className="flex h-8 w-8 items-center justify-center rounded-full bg-slate-200 text-xs font-semibold text-slate-700"
          title={name}
        >
          {name.slice(0, 1).toUpperCase()}
        </Link>
      </header>

      <main className="mx-auto w-full max-w-3xl flex-1 px-4 pb-20 pt-4">{children}</main>

      <nav className="fixed bottom-0 left-0 right-0 z-[1100] border-t border-slate-200 bg-white">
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
