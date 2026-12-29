import { redirect } from "next/navigation";
import { getSession } from "@/lib/auth";
import { db } from "@/lib/db";
import { AdminChrome } from "./AdminChrome";

export const dynamic = "force-dynamic";

export default async function AdminAppLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  const session = await getSession();
  if (!session || (session.role !== "ADMIN" && session.role !== "REVIEWER")) redirect("/admin/login");

  // The stored role and status win over the session, so removing or
  // suspending a reviewer locks them out at once.
  const user = await db.user.findUnique({
    where: { id: session.userId },
    select: { role: true, isSuspended: true, isSuperAdmin: true, email: true, phone: true },
  });
  if (!user || user.role !== session.role || user.isSuspended) redirect("/admin/login");

  return (
    <AdminChrome
      email={user.email ?? user.phone ?? ""}
      reviewer={String(user.role) === "REVIEWER"}
      superAdmin={String(user.role) === "ADMIN" && Boolean(user.isSuperAdmin)}
    >
      {children}
    </AdminChrome>
  );
}
