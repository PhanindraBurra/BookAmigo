import { db } from "@/lib/db";
import { AdminPageHeader } from "@/components/admin/AdminPageHeader";
import { AdminPanel } from "@/components/admin/AdminPanel";
import {
  createBanner,
  toggleBanner,
  deleteBanner,
  createTestimonial,
  toggleTestimonial,
  deleteTestimonial,
  createFaq,
  toggleFaq,
  deleteFaq,
} from "./actions";

export default async function AdminContentPage() {
  const [banners, testimonials, faqs] = await Promise.all([
    db.banner.findMany({ orderBy: { sortOrder: "asc" } }),
    db.testimonial.findMany({ orderBy: { createdAt: "desc" } }),
    db.faq.findMany({ orderBy: { sortOrder: "asc" } }),
  ]);

  return (
    <div className="flex flex-col gap-6">
      <AdminPageHeader eyebrow="Brand & merchandising" title="Content" description="Manage customer-facing banners, testimonials and frequently asked questions." />

      <AdminPanel className="p-5">
        <h2 className="mb-3 font-semibold text-slate-900">Hero banners</h2>
        <div className="flex flex-col gap-2">
          {banners.map((b) => (
            <div key={b.id} className="flex items-center justify-between rounded-lg border border-slate-200 p-3">
              <div>
                <p className="text-sm font-medium text-slate-900">{b.title}</p>
              </div>
              <div className="flex items-center gap-3">
                <span className={`rounded-full px-2 py-0.5 text-xs ${b.isActive ? "bg-emerald-100 text-emerald-700" : "bg-slate-200 text-slate-600"}`}>
                  {b.isActive ? "Active" : "Inactive"}
                </span>
                <form action={toggleBanner.bind(null, b.id)}>
                  <button className="text-xs font-medium text-teal-600 hover:underline">
                    {b.isActive ? "Deactivate" : "Activate"}
                  </button>
                </form>
                <form action={deleteBanner.bind(null, b.id)}>
                  <button className="text-xs font-medium text-rose-600 hover:underline">Delete</button>
                </form>
              </div>
            </div>
          ))}
          {banners.length === 0 && <p className="text-sm text-slate-500">No banners yet.</p>}
        </div>
        <form action={createBanner} className="mt-4 flex flex-col gap-2 border-t border-slate-100 pt-4 sm:flex-row">
          <input name="title" placeholder="Title" required className="flex-1 rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <input name="subtitle" placeholder="Subtitle (optional)" className="flex-1 rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <input name="linkUrl" placeholder="Link (optional)" className="flex-1 rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <button className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white">Add banner</button>
        </form>
      </AdminPanel>

      <AdminPanel className="p-5">
        <h2 className="mb-3 font-semibold text-slate-900">Testimonials</h2>
        <div className="flex flex-col gap-2">
          {testimonials.map((t) => (
            <div key={t.id} className="flex items-center justify-between rounded-lg border border-slate-200 p-3">
              <div>
                <p className="text-sm font-medium text-slate-900">
                  {t.author} &middot; {t.rating}&#9733;
                </p>
                <p className="text-xs text-slate-500">&ldquo;{t.quote}&rdquo;</p>
              </div>
              <div className="flex items-center gap-3">
                <span className={`rounded-full px-2 py-0.5 text-xs ${t.isActive ? "bg-emerald-100 text-emerald-700" : "bg-slate-200 text-slate-600"}`}>
                  {t.isActive ? "Active" : "Inactive"}
                </span>
                <form action={toggleTestimonial.bind(null, t.id)}>
                  <button className="text-xs font-medium text-teal-600 hover:underline">
                    {t.isActive ? "Deactivate" : "Activate"}
                  </button>
                </form>
                <form action={deleteTestimonial.bind(null, t.id)}>
                  <button className="text-xs font-medium text-rose-600 hover:underline">Delete</button>
                </form>
              </div>
            </div>
          ))}
          {testimonials.length === 0 && <p className="text-sm text-slate-500">No testimonials yet.</p>}
        </div>
        <form action={createTestimonial} className="mt-4 flex flex-col gap-2 border-t border-slate-100 pt-4 sm:flex-row">
          <input name="authorName" placeholder="Author name" required className="flex-1 rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <input name="quote" placeholder="Quote" required className="flex-[2] rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <input name="rating" type="number" min={1} max={5} defaultValue={5} className="w-20 rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <button className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white">Add</button>
        </form>
      </AdminPanel>

      <AdminPanel className="p-5">
        <h2 className="mb-3 font-semibold text-slate-900">FAQs</h2>
        <div className="flex flex-col gap-2">
          {faqs.map((f) => (
            <div key={f.id} className="flex items-center justify-between rounded-lg border border-slate-200 p-3">
              <div>
                <p className="text-sm font-medium text-slate-900">{f.question}</p>
                <p className="text-xs text-slate-500">{f.answer}</p>
              </div>
              <div className="flex items-center gap-3">
                <span className={`rounded-full px-2 py-0.5 text-xs ${f.isActive ? "bg-emerald-100 text-emerald-700" : "bg-slate-200 text-slate-600"}`}>
                  {f.isActive ? "Active" : "Inactive"}
                </span>
                <form action={toggleFaq.bind(null, f.id)}>
                  <button className="text-xs font-medium text-teal-600 hover:underline">
                    {f.isActive ? "Deactivate" : "Activate"}
                  </button>
                </form>
                <form action={deleteFaq.bind(null, f.id)}>
                  <button className="text-xs font-medium text-rose-600 hover:underline">Delete</button>
                </form>
              </div>
            </div>
          ))}
          {faqs.length === 0 && <p className="text-sm text-slate-500">No FAQs yet.</p>}
        </div>
        <form action={createFaq} className="mt-4 flex flex-col gap-2 border-t border-slate-100 pt-4 sm:flex-row">
          <input name="question" placeholder="Question" required className="flex-1 rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <input name="answer" placeholder="Answer" required className="flex-[2] rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          <button className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white">Add</button>
        </form>
      </AdminPanel>
    </div>
  );
}
