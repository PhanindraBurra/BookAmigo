import { redirect } from "next/navigation";
import { getSession } from "@/lib/auth";
import { db } from "@/lib/db";
import { getCustomerLocation } from "@/lib/customerLocation";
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

  const { addresses, current } = await getCustomerLocation(session.userId);

  return (
    <CustomerChrome
      name={profile.name}
      locations={addresses.map((a) => ({ id: a.id, label: a.label, city: a.city }))}
      currentLocationId={current?.id ?? null}
    >
      {children}
    </CustomerChrome>
  );
}
