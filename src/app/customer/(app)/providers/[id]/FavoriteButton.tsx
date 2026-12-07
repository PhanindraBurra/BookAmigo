"use client";

import { useState, useTransition } from "react";
import { Heart } from "lucide-react";
import { toggleFavorite } from "./actions";

export function FavoriteButton({
  agentId,
  initialFavorite,
}: {
  agentId: string;
  initialFavorite: boolean;
}) {
  const [isFavorite, setIsFavorite] = useState(initialFavorite);
  const [pending, startTransition] = useTransition();

  return (
    <button
      onClick={() =>
        startTransition(async () => {
          const res = await toggleFavorite(agentId);
          if (!res.error) setIsFavorite((prev) => !prev);
        })
      }
      disabled={pending}
      className={`flex items-center gap-1.5 rounded-lg border px-3 py-2 text-sm font-medium transition ${
        isFavorite
          ? "border-rose-300 bg-rose-50 text-rose-600"
          : "border-slate-300 text-slate-600 hover:border-slate-400"
      }`}
    >
      <Heart className={`h-4 w-4 ${isFavorite ? "fill-rose-500 text-rose-500" : ""}`} />
      {isFavorite ? "Saved" : "Save"}
    </button>
  );
}
