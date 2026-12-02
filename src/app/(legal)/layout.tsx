import Link from "next/link";
import { Wordmark } from "@/components/Wordmark";
import { SiteFooter } from "@/components/SiteFooter";

export default function LegalLayout({ children }: { children: React.ReactNode }) {
  return (
    <div className="flex flex-1 flex-col bg-white">
      <header className="border-b border-slate-100 px-4 py-3">
        <Link href="/" className="text-lg font-bold text-slate-900">
          <Wordmark />
        </Link>
      </header>
      <main className="mx-auto w-full max-w-3xl flex-1 px-4 py-8 text-sm leading-relaxed text-slate-700 [&_h1]:mb-1 [&_h1]:text-2xl [&_h1]:font-bold [&_h1]:text-slate-900 [&_h2]:mb-2 [&_h2]:mt-6 [&_h2]:text-base [&_h2]:font-semibold [&_h2]:text-slate-900 [&_li]:mb-1 [&_p]:mb-3 [&_ul]:mb-3 [&_ul]:list-disc [&_ul]:pl-5 [&_a]:text-teal-700 [&_a]:underline">
        {children}
      </main>
      <SiteFooter />
    </div>
  );
}
