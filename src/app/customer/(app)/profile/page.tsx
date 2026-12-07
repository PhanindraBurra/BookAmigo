import Link from "next/link";
import { redirect } from "next/navigation";
import { Heart, MapPin, Wallet } from "lucide-react";
import { db } from "@/lib/db";
import { getSession } from "@/lib/auth";
import { getWalletBalance } from "@/lib/wallet";
import { updateProfile, logout } from "./actions";
import { SavedAddresses } from "./SavedAddresses";
import { formatRs } from "@/lib/money";

export default async function CustomerProfilePage() {
  const session = await getSession();
  if (!session) redirect("/customer/login");

  const [profile, user, addresses, walletBalance] = await Promise.all([
    db.customerProfile.findUnique({ where: { userId: session.userId } }),
    db.user.findUnique({ where: { id: session.userId } }),
    db.address.findMany({
      where: { customerId: session.userId },
      orderBy: { createdAt: "desc" },
      include: { _count: { select: { bookings: true } } },
    }),
    getWalletBalance(session.userId),
  ]);
  if (!profile) redirect("/customer/login");

  return (
    <div className="flex flex-col gap-6">
      <h1 className="text-xl font-bold text-slate-900">Profile</h1>

      <section className="rounded-xl border border-slate-200 bg-white p-4">
        <h2 className="mb-3 font-semibold text-slate-900">Your details</h2>
        <p className="mb-3 text-sm text-slate-500">
          {user?.phone ?? user?.email}
        </p>
        <form action={updateProfile} className="flex flex-col gap-3">
          <label className="flex flex-col gap-1.5 text-sm font-medium text-slate-700">
            Name
            <input
              name="name"
              defaultValue={profile.name ?? ""}
              required
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm outline-none focus:border-teal-500"
            />
          </label>
          <label className="flex flex-col gap-1.5 text-sm font-medium text-slate-700">
            Language
            <select
              name="language"
              defaultValue="en"
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm outline-none focus:border-teal-500"
            >
              <option value="en">English</option>
              <option value="hi">Hindi</option>
              <option value="kn">Kannada</option>
              <option value="ta">Tamil</option>
            </select>
          </label>
          <button className="self-start rounded-lg bg-teal-600 px-4 py-2 text-sm font-medium text-white hover:bg-teal-700">
            Save changes
          </button>
        </form>
      </section>

      <section className="flex flex-col rounded-xl border border-slate-200 bg-white p-4">
        <h2 className="mb-3 flex items-center gap-1.5 font-semibold text-slate-900">
          <MapPin className="h-4 w-4" /> Saved addresses
        </h2>
        <SavedAddresses
          addresses={addresses.map(({ _count, ...a }) => ({
            ...a,
            inUse: _count.bookings > 0,
            houseNo: "",
            contactName: "",
            contactPhone: "",
            latitude: a.lat ?? 0,
            longitude: a.lng ?? 0,
          }))}
          defaults={{ contactName: profile.name ?? "", contactPhone: user?.phone?.replace(/^\+91/, "") ?? "" }}
        />
      </section>

      <Link
        href="/customer/wallet"
        className="flex items-center justify-between rounded-xl border border-slate-200 bg-white p-4 text-sm font-medium text-slate-700 hover:border-teal-400"
      >
        <span className="flex items-center gap-2">
          <Wallet className="h-4 w-4" /> Wallet
        </span>
        <span className="text-teal-600">{formatRs(walletBalance)}</span>
      </Link>

      <Link
        href="/customer/favorites"
        className="flex items-center gap-2 rounded-xl border border-slate-200 bg-white p-4 text-sm font-medium text-slate-700 hover:border-teal-400"
      >
        <Heart className="h-4 w-4" /> Favorite providers
      </Link>

      <form action={logout}>
        <button className="w-full rounded-lg border border-rose-200 px-4 py-2.5 text-sm font-medium text-rose-600 hover:bg-rose-50">
          Log out
        </button>
      </form>
    </div>
  );
}
