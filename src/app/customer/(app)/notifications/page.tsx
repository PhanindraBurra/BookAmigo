import { redirect } from "next/navigation";
import { Bell } from "lucide-react";
import { db } from "@/lib/db";
import { getSession } from "@/lib/auth";
import { formatDistanceToNow } from "date-fns";

export default async function CustomerNotificationsPage() {
  const session = await getSession();
  if (!session) redirect("/customer/login");

  const notifications = await db.notification.findMany({
    where: { userId: session.userId },
    orderBy: { createdAt: "desc" },
    take: 50,
  });

  return (
    <div className="flex flex-col gap-4">
      <h1 className="text-xl font-bold text-slate-900">Notifications</h1>
      {notifications.length === 0 && (
        <p className="text-sm text-slate-500">You&apos;re all caught up.</p>
      )}
      <div className="flex flex-col gap-2">
        {notifications.map((n) => (
          <div
            key={n.id}
            className={`flex gap-3 rounded-xl border p-3 ${
              n.isRead ? "border-slate-200 bg-white" : "border-teal-200 bg-teal-50"
            }`}
          >
            <Bell className="mt-0.5 h-4 w-4 shrink-0 text-teal-600" />
            <div>
              <p className="text-sm font-medium text-slate-900">{n.title}</p>
              <p className="text-sm text-slate-600">{n.body}</p>
              <p className="mt-1 text-xs text-slate-400">
                {formatDistanceToNow(n.createdAt, { addSuffix: true })}
              </p>
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}
