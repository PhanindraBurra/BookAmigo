import { redirect } from "next/navigation";
import { db } from "@/lib/db";
import { getSession } from "@/lib/auth";
import {
  updateAgentProfile,
  updatePricing,
  addService,
  logout,
} from "./actions";
import { WeeklyHoursForm } from "./WeeklyHoursForm";
import { TimeOffForm } from "./TimeOffForm";
import { daysFromRows } from "@/lib/weeklyHours";
import { dateKey } from "@/lib/slots";

// Today in server time (India), as "2026-10-27".
function todayKey() {
  return dateKey(new Date());
}
import { BaseLocationForm } from "./BaseLocationForm";
import { PayoutDetailsForm } from "./PayoutDetailsForm";
import { rupeesInputValue } from "@/lib/money";


export default async function AgentProfilePage() {
  const session = await getSession();
  if (!session) redirect("/agent/login");
  const today = todayKey();

  const [agent, user, allCategories] = await Promise.all([
    db.agentProfile.findUnique({
      where: { userId: session.userId },
      include: {
        services: { include: { service: true } },
        availability: true,
        timeOff: { where: { date: { gte: today } }, orderBy: { date: "asc" }, select: { id: true, date: true } },
      },
    }),
    db.user.findUnique({ where: { id: session.userId } }),
    db.serviceCategory.findMany({ where: { active: true }, orderBy: { sortOrder: "asc" } }),
  ]);
  if (!agent) redirect("/agent/login");

  const offeredIds = new Set(agent.services.map((s) => s.serviceId));
  const availableToAdd = allCategories.filter((c) => !offeredIds.has(c.id));

  return (
    <div className="flex flex-col gap-6">
      <h1 className="text-xl font-bold text-slate-900">Profile</h1>

      <section className="rounded-xl border border-slate-200 bg-white p-4">
        <h2 className="mb-3 font-semibold text-slate-900">Your details</h2>
        <p className="mb-3 text-sm text-slate-500">{user?.phone ?? user?.email}</p>
        <form action={updateAgentProfile} className="flex flex-col gap-3">
          <input
            name="name"
            defaultValue={agent.name}
            required
            className="rounded-lg border border-slate-300 px-3 py-2 text-sm outline-none focus:border-teal-500"
          />
          <textarea
            name="bio"
            defaultValue={agent.bio ?? ""}
            rows={2}
            placeholder="Short bio"
            className="rounded-lg border border-slate-300 px-3 py-2 text-sm outline-none focus:border-teal-500"
          />
          <div className="grid grid-cols-2 gap-2">
            <input
              name="serviceArea"
              defaultValue={agent.serviceArea ?? ""}
              placeholder="Service area"
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm outline-none focus:border-teal-500"
            />
            <input
              name="experienceYears"
              type="number"
              min={0}
              defaultValue={agent.experienceYears}
              placeholder="Years experience"
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm outline-none focus:border-teal-500"
            />
          </div>
          <input
            name="languages"
            defaultValue={agent.languages.join(", ")}
            placeholder="Languages (comma-separated)"
            className="rounded-lg border border-slate-300 px-3 py-2 text-sm outline-none focus:border-teal-500"
          />
          <button className="self-start rounded-lg bg-teal-600 px-4 py-2 text-sm font-medium text-white hover:bg-teal-700">
            Save changes
          </button>
        </form>
      </section>

      <section className="rounded-xl border border-slate-200 bg-white p-4">
        <h2 className="mb-3 font-semibold text-slate-900">Work location</h2>
        <BaseLocationForm
          initial={
            agent.baseLatitude != null && agent.baseLongitude != null
              ? { lat: agent.baseLatitude, lng: agent.baseLongitude }
              : null
          }
          radiusKm={agent.serviceRadiusKm}
        />
      </section>

      <section id="payout-details" className="rounded-xl border border-slate-200 bg-white p-4">
        <h2 className="mb-3 font-semibold text-slate-900">Payout details</h2>
        <PayoutDetailsForm
          initial={{
            payoutUpiId: agent.payoutUpiId,
            payoutAccountName: agent.payoutAccountName,
            payoutAccountNumber: agent.payoutAccountNumber,
            payoutIfsc: agent.payoutIfsc,
          }}
        />
      </section>

      <section className="rounded-xl border border-slate-200 bg-white p-4">
        <h2 className="mb-3 font-semibold text-slate-900">Services & pricing</h2>
        <div className="flex flex-col gap-3">
          {agent.services.map((s) => (
            <form
              key={s.id}
              action={updatePricing.bind(null, s.id)}
              className="flex items-center gap-2"
            >
              <span className="flex-1 text-sm text-slate-700">{s.service.name}</span>
              <span className="text-sm text-slate-400">Rs</span>
              <input
                name="hourlyRate"
                type="number"
                min={1}
                defaultValue={rupeesInputValue(s.hourlyRate)}
                className="w-24 rounded-lg border border-slate-300 px-2 py-1.5 text-sm outline-none focus:border-teal-500"
              />
              <span className="text-sm text-slate-400">/hr</span>
              <button className="rounded-lg border border-teal-600 px-3 py-1.5 text-sm font-medium text-teal-600 hover:bg-teal-50">
                Save
              </button>
            </form>
          ))}
        </div>

        {availableToAdd.length > 0 && (
          <form action={addService} className="mt-4 flex items-center gap-2 border-t border-slate-100 pt-4">
            <select
              name="serviceId"
              className="flex-1 rounded-lg border border-slate-300 px-2 py-1.5 text-sm"
            >
              {availableToAdd.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.name}
                </option>
              ))}
            </select>
            <input
              name="newHourlyRate"
              type="number"
              min={1}
              placeholder="Rate/hr"
              className="w-24 rounded-lg border border-slate-300 px-2 py-1.5 text-sm"
            />
            <button className="rounded-lg bg-slate-900 px-3 py-1.5 text-sm font-medium text-white">
              Add
            </button>
          </form>
        )}
      </section>

      <section id="availability" className="scroll-mt-20 rounded-xl border border-slate-200 bg-white p-4">
        <h2 className="mb-1 font-semibold text-slate-900">Working hours</h2>
        <p className="mb-3 text-xs text-slate-500">
          Customers can only book you on these days, between these times. A job never runs into your break.
        </p>
        <WeeklyHoursForm initial={daysFromRows(agent.availability)} />
      </section>

      <section id="days-off" className="scroll-mt-20 rounded-xl border border-slate-200 bg-white p-4">
        <h2 className="mb-1 font-semibold text-slate-900">Days off</h2>
        <p className="mb-3 text-xs text-slate-500">Holidays or personal days. Customers can&apos;t book you on these dates.</p>
        <TimeOffForm upcoming={agent.timeOff} today={today} />
      </section>

      <form action={logout}>
        <button className="w-full rounded-lg border border-rose-200 px-4 py-2.5 text-sm font-medium text-rose-600 hover:bg-rose-50">
          Log out
        </button>
      </form>
    </div>
  );
}
