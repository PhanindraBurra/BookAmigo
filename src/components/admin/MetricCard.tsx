import type { LucideIcon } from "lucide-react";

export function MetricCard({ label, value, icon: Icon, tone = "surface" }: { label: string; value: string | number; icon: LucideIcon; tone?: "navy" | "gold" | "surface" }) {
  return (
    <div className="rounded-2xl border border-[#EDE4D3] bg-white p-5 shadow-[0_8px_30px_rgba(11,23,57,0.05)]">
      <div className="flex items-center justify-between">
        <p className="text-sm font-medium text-slate-500">{label}</p>
        <span className={`rounded-xl p-2 ${tone === "navy" ? "bg-[#0B1739] text-[#FFD25A]" : tone === "gold" ? "bg-[#FFF2C7] text-[#A56D00]" : "bg-[#FAF6EE] text-[#0B1739]"}`}><Icon aria-hidden="true" className="h-4 w-4" /></span>
      </div>
      <p className="mt-4 text-3xl font-semibold tracking-tight text-[#0B1739]">{value}</p>
    </div>
  );
}
