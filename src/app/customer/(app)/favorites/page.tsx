import Link from "next/link";
import { Star, BadgeCheck } from "lucide-react";
import { db } from "@/lib/db";
import { getSession } from "@/lib/auth";
import { redirect } from "next/navigation";

export default async function FavoritesPage() {
  const session = await getSession();
  if (!session) redirect("/customer/login");

  const profile = await db.customerProfile.findUnique({
    where: { userId: session.userId },
    include: {
      favorites: {
        include: { services: { include: { service: true }, take: 1 } },
      },
    },
  });

  return (
    <div className="flex flex-col gap-4">
      <h1 className="text-xl font-bold text-slate-900">Favorites</h1>
      {(!profile || profile.favorites.length === 0) && (
        <p className="text-sm text-slate-500">
          You haven&apos;t saved any providers yet.
        </p>
      )}
      <div className="flex flex-col gap-2">
        {profile?.favorites.map((agent) => (
          <Link
            key={agent.id}
            href={`/customer/providers/${agent.id}`}
            className="flex items-center gap-3 rounded-xl border border-slate-200 bg-white p-3"
          >
            <div className="flex h-12 w-12 items-center justify-center rounded-full bg-slate-200 font-semibold text-slate-600">
              {agent.name.slice(0, 1)}
            </div>
            <div className="min-w-0 flex-1">
              <div className="flex items-center gap-1">
                <p className="truncate font-medium text-slate-900">{agent.name}</p>
                {agent.verificationStatus === "APPROVED" && (
                  <BadgeCheck className="h-4 w-4 text-teal-600" />
                )}
              </div>
              <p className="truncate text-xs text-slate-500">
                {agent.services[0]?.service.name}
              </p>
            </div>
            <div className="flex items-center gap-1 text-xs text-amber-600">
              <Star className="h-3.5 w-3.5 fill-amber-500 text-amber-500" />
              {agent.ratingAvg.toFixed(1)}
            </div>
          </Link>
        ))}
      </div>
    </div>
  );
}
