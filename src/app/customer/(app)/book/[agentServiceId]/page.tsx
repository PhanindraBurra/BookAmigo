import { notFound, redirect } from "next/navigation";
import Link from "next/link";
import { db } from "@/lib/db";
import { getSession } from "@/lib/auth";
import { getWalletBalance } from "@/lib/wallet";
import { getCustomerLocation } from "@/lib/customerLocation";
import { agentCoverage } from "@/lib/geo";
import { onlinePaymentAvailable } from "@/lib/razorpay";
import { BOOKABLE_AGENT } from "@/lib/agents";
import { agentSchedule } from "@/lib/agentSchedule";
import { availableSlots } from "@/lib/slots";
import { couponBenefit, couponTerms } from "@/lib/coupons";
import { BookingForm } from "./BookingForm";
import { quoteBooking } from "./actions";

export default async function BookServicePage({
  params,
}: {
  params: Promise<{ agentServiceId: string }>;
}) {
  const { agentServiceId } = await params;
  const session = await getSession();
  if (!session) redirect("/customer/login");

  const agentService = await db.agentService.findFirst({
    where: { id: agentServiceId, agent: BOOKABLE_AGENT },
    include: { agent: true, service: true },
  });
  if (!agentService) notFound();

  const now = new Date();
  const [addresses, walletBalance, user, offers] = await Promise.all([
    db.address.findMany({
      where: { userId: session.userId },
      orderBy: [{ isDefault: "desc" }, { createdAt: "desc" }],
    }),
    getWalletBalance(session.userId),
    db.user.findUnique({ where: { id: session.userId }, include: { customerProfile: true } }),
    db.coupon.findMany({
      where: { active: true, validFrom: { lte: now }, validTo: { gte: now } },
      orderBy: { validTo: "asc" },
    }),
  ]);
  const initialQuote = await quoteBooking(agentServiceId);
  if (initialQuote.error) notFound();

  return (
    <div className="flex flex-col gap-4">
      <Link
        href={`/customer/providers/${agentService.agentId}`}
        className="text-sm text-slate-400 hover:text-slate-600"
      >
        &larr; Back to profile
      </Link>
      <div>
        <h1 className="text-xl font-bold text-teal-700">Checkout</h1>
        <p className="text-sm text-slate-500">
          {agentService.service.name} with {agentService.agent.name}
        </p>
      </div>

      <BookingForm
        agentServiceId={agentService.id}
        serviceName={agentService.service.name}
        hourlyRate={agentService.price}
        minDuration={60}
        contact={user?.phone ?? user?.email ?? ""}
        addresses={addresses.map((a) => ({
          id: a.id,
          label: a.label,
          houseNo: "",
          line1: a.line1,
          landmark: a.landmark,
          city: a.city,
          contactName: "",
          contactPhone: "",
          latitude: a.lat ?? 0,
          longitude: a.lng ?? 0,
          covered: a.lat != null && a.lng != null ? agentCoverage({ lat: a.lat, lng: a.lng }, 10, { lat: a.lat, lng: a.lng }).withinCoverage : true,
        }))}
        addressDefaults={{
          contactName: user?.customerProfile?.name ?? "",
          contactPhone: user?.phone?.replace(/^\+91/, "") ?? "",
        }}
        initialSlots={[]}
        offers={offers.map((c) => ({ code: c.code, benefit: couponBenefit(c), terms: couponTerms(c) }))}
        walletBalance={walletBalance}
        onlinePayment={onlinePaymentAvailable()}
        initialQuote={{
          bill: {
            subtotal: initialQuote.totalPaise,
            platformFee: 0,
            taxAmount: 0,
            couponDiscount: 0,
            walletCredit: 0,
            totalAmount: initialQuote.totalPaise,
          },
          coupon: null,
        }}
      />
    </div>
  );
}
