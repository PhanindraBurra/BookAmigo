import Link from "next/link";
import { redirect } from "next/navigation";
import { ArrowLeft, Wallet as WalletIcon } from "lucide-react";
import { db } from "@/lib/db";
import { getSession } from "@/lib/auth";
import { getWalletBalance } from "@/lib/wallet";
import { formatRs } from "@/lib/money";

export default async function WalletPage() {
  const session = await getSession();
  if (!session || session.role !== "CUSTOMER") redirect("/customer/login");

  const [balance, transactions] = await Promise.all([
    getWalletBalance(session.userId),
    db.walletTransaction.findMany({
      where: { customerId: session.userId },
      orderBy: { createdAt: "desc" },
      take: 50,
    }),
  ]);

  return (
    <div className="flex flex-col gap-4">
      <Link href="/customer/profile" className="flex items-center gap-1 text-sm text-slate-400 hover:text-slate-600">
        <ArrowLeft className="h-4 w-4" /> Back to profile
      </Link>

      <div className="rounded-xl bg-teal-600 p-5 text-white">
        <div className="flex items-center gap-2 text-sm text-teal-100">
          <WalletIcon className="h-4 w-4" /> Wallet balance
        </div>
        <p className="mt-1 text-3xl font-bold">{formatRs(balance)}</p>
        <p className="mt-1 text-xs text-teal-100">
          Credited from cancellations and rejected bookings. Applied automatically at checkout when you opt in.
        </p>
      </div>

      <section className="rounded-xl border border-slate-200 bg-white p-4">
        <h2 className="mb-3 font-semibold text-slate-900">Transaction history</h2>
        <div className="flex flex-col divide-y divide-slate-100">
          {transactions.map((t) => (
            <div key={t.id} className="flex items-center justify-between py-3 text-sm">
              <div>
                <p className="font-medium text-slate-900">
                  {t.type === "credit" ? "Credit" : "Debit"}
                  {t.reference ? ` · ${t.reference}` : ""}
                </p>
                <p className="text-xs text-slate-400">{t.createdAt.toLocaleString()}</p>
              </div>
              <span className={t.amount >= 0 ? "font-semibold text-emerald-600" : "font-semibold text-rose-600"}>
                {t.amount >= 0 ? "+" : "-"}{formatRs(Math.abs(t.amount))}
              </span>
            </div>
          ))}
          {transactions.length === 0 && (
            <p className="py-3 text-sm text-slate-500">No wallet activity yet.</p>
          )}
        </div>
      </section>
    </div>
  );
}
