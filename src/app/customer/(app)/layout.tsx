import { redirect } from "next/navigation";
import { getSession } from "@/lib/auth";
import { db } from "@/lib/db";
import { CustomerChrome } from "./CustomerChrome";

export default async function CustomerAppLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  const session = await getSession();
  if (!session || session.role !== "CUSTOMER") redirect("/customer/login");

  const profile = await db.customerProfile.findUnique({
    where: { userId: session.userId },
  });
  if (!profile) redirect("/customer/login");

  const addresses = await db.address.findMany({
    where: { userId: session.userId },
    orderBy: [{ isDefault: "desc" }, { createdAt: "desc" }],
    select: { id: true, label: true, city: true },
  });

  return (
    <CustomerChrome
      name={profile.name ?? "Customer"}
      locations={addresses}
      currentLocationId={addresses[0]?.id ?? null}
    >
      {children}
    </CustomerChrome>
  );
}
