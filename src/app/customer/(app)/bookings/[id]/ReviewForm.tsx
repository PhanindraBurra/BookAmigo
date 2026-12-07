"use client";

import { useState, useTransition } from "react";
import { useRouter } from "next/navigation";
import { Star } from "lucide-react";
import { submitReview } from "./actions";

export function ReviewForm({ bookingId }: { bookingId: string }) {
  const router = useRouter();
  const [rating, setRating] = useState(5);
  const [comment, setComment] = useState("");
  const [pending, startTransition] = useTransition();
  const [error, setError] = useState<string | null>(null);

  return (
    <div className="rounded-xl border border-slate-200 bg-white p-4">
      <h3 className="mb-2 font-semibold text-slate-900">Rate this service</h3>
      <div className="mb-3 flex gap-1">
        {[1, 2, 3, 4, 5].map((n) => (
          <button
            key={n}
            type="button"
            aria-label={`Rate ${n} out of 5`}
            aria-pressed={rating === n}
            onClick={() => setRating(n)}
          >
            <Star
              className={`h-6 w-6 ${
                n <= rating ? "fill-amber-500 text-amber-500" : "text-slate-200"
              }`}
            />
          </button>
        ))}
      </div>
      <textarea
        value={comment}
        onChange={(e) => setComment(e.target.value)}
        placeholder="Share details of your experience (optional)"
        className="mb-2 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm outline-none focus:border-teal-500"
        rows={3}
      />
      {error && <p className="mb-2 text-sm text-rose-600">{error}</p>}
      <button
        disabled={pending}
        onClick={() =>
          startTransition(async () => {
            const res = await submitReview(bookingId, String(rating), rating);
            if (!res.ok) setError(res.error ?? "Could not submit review.");
            else router.refresh();
          })
        }
        className="rounded-lg bg-teal-600 px-4 py-2 text-sm font-medium text-white hover:bg-teal-700 disabled:opacity-60"
      >
        {pending ? "Submitting..." : "Submit review"}
      </button>
    </div>
  );
}
