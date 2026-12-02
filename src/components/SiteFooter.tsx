import Link from "next/link";
import { Wordmark } from "@/components/Wordmark";

const LINKS = [
  { href: "/services", label: "Services & pricing" },
  { href: "/terms", label: "Terms" },
  { href: "/privacy", label: "Privacy" },
  { href: "/refund-policy", label: "Refunds & cancellations" },
  { href: "/service-delivery", label: "Shipping & delivery" },
  { href: "/contact", label: "Contact" },
  { href: "/delete-account", label: "Delete account" },
];

export function SiteFooter() {
  return (
    <footer className="border-t border-slate-100 px-4 py-5 text-center text-xs text-slate-400">
      <nav className="mb-2 flex flex-wrap justify-center gap-x-4 gap-y-1">
        {LINKS.map((l) => (
          <Link key={l.href} href={l.href} className="hover:text-slate-600">
            {l.label}
          </Link>
        ))}
      </nav>
      <Wordmark /> &middot; Book with confidence. Connect with people. Create opportunity.
    </footer>
  );
}
