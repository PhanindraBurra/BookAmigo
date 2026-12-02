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
  const [location, walletBalance, user, schedule, offers] = await Promise.all([
    getCustomerLocation(session.userId),
    getWalletBalance(session.userId),
    db.user.findUnique({ where: { id: session.userId }, include: { customerProfile: true } }),
    agentSchedule(agentService.agentId),
    db.coupon.findMany({
      where: { active: true, validFrom: { lte: now }, validTo: { gte: now } },
      orderBy: { validTo: "asc" },
    }),
  ]);
  const initialQuote = await quoteBooking({
    agentServiceId,
    durationMins: agentService.minDuration,
    couponCode: "",
    useWallet: false,
  });
  if (!initialQuote.ok) notFound();

  // The header's chosen address first, then the rest.
  const addresses = [
    ...(location.current ? [location.current] : []),
    ...location.addresses.filter((a) => a.id !== location.current?.id),
  ];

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
        hourlyRate={agentService.hourlyRate}
        minDuration={agentService.minDuration}
        contact={user?.phone ?? user?.email ?? ""}
        addresses={addresses.map((a) => ({
          id: a.id,
          label: a.label,
          houseNo: a.houseNo,
          line1: a.line1,
          landmark: a.landmark,
          city: a.city,
          contactName: a.contactName,
          contactPhone: a.contactPhone,
          latitude: a.latitude,
          longitude: a.longitude,
          covered: agentCoverage(agentService.agent, { lat: a.latitude, lng: a.longitude }).covers,
        }))}
        addressDefaults={{
          contactName: user?.customerProfile?.name ?? "",
          contactPhone: user?.phone?.replace(/^\+91/, "") ?? "",
        }}
        initialSlots={availableSlots({ ...schedule, durationMins: agentService.minDuration })}
        offers={offers.map((c) => ({ code: c.code, benefit: couponBenefit(c), terms: couponTerms(c) }))}
        walletBalance={walletBalance}
        onlinePayment={onlinePaymentAvailable()}
        initialQuote={{ bill: initialQuote.bill, coupon: initialQuote.coupon }}
      />
    </div>
  );
}
