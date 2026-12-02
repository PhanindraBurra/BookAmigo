import Link from "next/link";
import { notFound, redirect } from "next/navigation";
import { format } from "date-fns";
import { MapPin, Navigation } from "lucide-react";
import { db } from "@/lib/db";
import { getSession } from "@/lib/auth";
import { StatusBadge } from "@/components/StatusBadge";
import { BookingChat } from "@/components/BookingChat";
import { statusLabel } from "@/lib/status";
import { directionsUrl } from "@/lib/geo";
import { TrackingMap } from "@/components/map";
import { formatAddress } from "@/lib/address";
import { JobActions } from "./JobActions";

const CONTACT_VISIBLE: string[] = ["ACCEPTED", "ON_THE_WAY", "ARRIVED", "IN_PROGRESS"];
import { LiveLocationSharer } from "./LiveLocationSharer";
import { formatRs } from "@/lib/money";

export default async function AgentJobDetailPage({
  params,
}: {
  params: Promise<{ id: string }>;
}) {
  const { id } = await params;
  const session = await getSession();
  if (!session) redirect("/agent/login");

  const agent = await db.agentProfile.findUnique({ where: { userId: session.userId } });
  if (!agent) redirect("/agent/login");

  const booking = await db.booking.findFirst({
    where: { id, agentId: agent.id },
    include: {
      service: true,
      address: true,
      customer: { include: { customerProfile: true } },
      statusEvents: { orderBy: { createdAt: "asc" } },
      chatMessages: { orderBy: { createdAt: "asc" } },
      payment: true,
    },
  });
  if (!booking) notFound();

  const earnings = Math.round((booking.hourlyRate * booking.durationMins) / 60);
  const destination = { lat: booking.address.latitude, lng: booking.address.longitude };
  const enRoute = ["ACCEPTED", "ON_THE_WAY", "ARRIVED"].includes(booking.status);

  return (
    <div className="flex flex-col gap-5 pb-4">
      <Link href="/agent/jobs" className="text-sm text-slate-400 hover:text-slate-600">
        &larr; All jobs
      </Link>

      <div className="rounded-xl border border-slate-200 bg-white p-4">
        <div className="flex items-start justify-between">
          <div>
            <p className="text-xs text-slate-400">Booking #{booking.id.slice(-8).toUpperCase()}</p>
            <h1 className="text-lg font-bold text-slate-900">{booking.service.name}</h1>
            <p className="text-sm text-slate-500">
              {format(booking.scheduledAt, "d MMM yyyy, h:mm a")} &middot; {booking.durationMins} mins
            </p>
          </div>
          <StatusBadge status={booking.status} />
        </div>

        <div className="mt-3 flex items-center gap-3 border-t border-slate-100 pt-3">
          <div className="flex h-10 w-10 items-center justify-center rounded-full bg-slate-200 font-semibold text-slate-600">
            {(booking.customer.customerProfile?.name ?? "C").slice(0, 1)}
          </div>
          <div className="flex-1">
            <p className="text-sm font-medium text-slate-900">
              {booking.customer.customerProfile?.name ?? "Customer"}
            </p>
          </div>
        </div>

        <div className="mt-3 flex items-start gap-2 border-t border-slate-100 pt-3 text-sm text-slate-600">
          <MapPin className="mt-0.5 h-4 w-4 shrink-0 text-slate-400" />
          <span>
            {booking.address.label} &mdash; {formatAddress(booking.address)}
            {booking.address.contactName && (
              <span className="block text-xs text-slate-500">
                Ask for {booking.address.contactName}
                {/* The number is shared only while the job is active. */}
                {CONTACT_VISIBLE.includes(booking.status) && booking.address.contactPhone && (
                  <>
                    {" · "}
                    <a href={`tel:+91${booking.address.contactPhone}`} className="font-medium text-teal-600 underline">
                      {booking.address.contactPhone}
                    </a>
                  </>
                )}
              </span>
            )}
          </span>
        </div>

        <div className="mt-3 flex justify-between border-t border-slate-100 pt-3 text-sm">
          <span className="text-slate-500">Payment ({booking.payment?.method === "CASH" ? "Cash" : "Online"})</span>
          <span className="font-semibold text-slate-900">{formatRs(booking.totalAmount)}</span>
        </div>
        <div className="flex justify-between text-sm">
          <span className="text-slate-500">Your expected earnings</span>
          <span className="font-semibold text-teal-700">{formatRs(earnings)}</span>
        </div>
      </div>

      {enRoute && (
        <section className="flex flex-col gap-2">
          <TrackingMap destination={destination} agent={null} />
          <a
            href={directionsUrl(destination)}
            target="_blank"
            rel="noopener noreferrer"
            className="flex items-center justify-center gap-2 rounded-lg bg-slate-900 px-4 py-2.5 text-sm font-semibold text-white hover:bg-slate-800"
          >
            <Navigation className="h-4 w-4" /> Navigate in Google Maps
          </a>
        </section>
      )}

      {booking.status === "ON_THE_WAY" && <LiveLocationSharer bookingId={booking.id} />}

      <JobActions bookingId={booking.id} status={booking.status} />

      <section>
        <h2 className="mb-2 font-semibold text-slate-900">Status timeline</h2>
        <ol className="flex flex-col gap-3 border-l-2 border-slate-200 pl-4">
          {booking.statusEvents.map((e) => (
            <li key={e.id} className="relative">
              <span className="absolute -left-[21px] top-1 h-2.5 w-2.5 rounded-full bg-teal-500" />
              <p className="text-sm font-medium text-slate-800">{statusLabel(e.status)}</p>
              <p className="text-xs text-slate-400">
                {format(e.createdAt, "d MMM, h:mm a")} {e.note ? `— ${e.note}` : ""}
              </p>
            </li>
          ))}
        </ol>
      </section>

      {["ACCEPTED", "ON_THE_WAY", "ARRIVED", "IN_PROGRESS", "COMPLETED"].includes(booking.status) && (
        <section>
          <h2 className="mb-2 font-semibold text-slate-900">Chat</h2>
          <BookingChat
            bookingId={booking.id}
            currentUserId={session.userId}
            messages={booking.chatMessages.map((m) => ({
              id: m.id,
              senderId: m.senderId,
              message: m.message,
              createdAt: m.createdAt.toISOString(),
            }))}
          />
        </section>
      )}
    </div>
  );
}
