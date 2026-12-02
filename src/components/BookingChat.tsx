"use client";

import { useState, useTransition } from "react";
import { useRouter } from "next/navigation";
import { Send } from "lucide-react";
import { sendChatMessage } from "@/lib/chatActions";

interface ChatMessage {
  id: string;
  senderId: string;
  message: string;
  createdAt: string;
}

export function BookingChat({
  bookingId,
  currentUserId,
  messages,
}: {
  bookingId: string;
  currentUserId: string;
  messages: ChatMessage[];
}) {
  const router = useRouter();
  const [text, setText] = useState("");
  const [pending, startTransition] = useTransition();

  function submit(e: React.FormEvent) {
    e.preventDefault();
    if (!text.trim()) return;
    startTransition(async () => {
      await sendChatMessage(bookingId, text);
      setText("");
      router.refresh();
    });
  }

  return (
    <div className="flex flex-col gap-3">
      <div className="flex max-h-72 flex-col gap-2 overflow-y-auto rounded-xl border border-slate-200 bg-white p-3">
        {messages.length === 0 && (
          <p className="text-center text-sm text-slate-400">
            No messages yet. Say hello!
          </p>
        )}
        {messages.map((m) => {
          const mine = m.senderId === currentUserId;
          return (
            <div key={m.id} className={`flex ${mine ? "justify-end" : "justify-start"}`}>
              <div
                className={`max-w-[75%] rounded-2xl px-3 py-2 text-sm ${
                  mine ? "bg-teal-600 text-white" : "bg-slate-100 text-slate-800"
                }`}
              >
                {m.message}
              </div>
            </div>
          );
        })}
      </div>
      <form onSubmit={submit} className="flex gap-2">
        <input
          value={text}
          onChange={(e) => setText(e.target.value)}
          placeholder="Type a message"
          className="flex-1 rounded-lg border border-slate-300 px-3 py-2 text-sm outline-none focus:border-teal-500"
        />
        <button
          type="submit"
          aria-label="Send message"
          disabled={pending}
          className="flex items-center justify-center rounded-lg bg-teal-600 px-3 py-2 text-white hover:bg-teal-700 disabled:opacity-60"
        >
          <Send className="h-4 w-4" />
        </button>
      </form>
    </div>
  );
}
