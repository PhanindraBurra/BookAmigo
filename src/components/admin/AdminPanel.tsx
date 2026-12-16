import type { ReactNode } from "react";

export function AdminPanel({ children, className = "" }: { children: ReactNode; className?: string }) {
  return <section className={`rounded-2xl border border-[#EDE4D3] bg-white shadow-[0_8px_30px_rgba(11,23,57,0.05)] ${className}`}>{children}</section>;
}
