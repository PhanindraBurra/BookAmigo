import type { Metadata } from "next";
import Link from "next/link";
import { BUSINESS } from "@/lib/business";
import { getCustomerTermsDocument } from "@/lib/legalDocuments";

export const metadata: Metadata = { title: "Customer Terms & Conditions — BookAmigo" };

export default function TermsPage() {
  const doc = getCustomerTermsDocument();
  return (
    <>
      <h1>{doc.title}</h1>
      <p className="text-xs text-slate-400">
        Operated by {BUSINESS.legalName} &middot; Effective Date: {BUSINESS.effectiveDateLabel}
      </p>
      <p className="text-xs text-slate-500">Registered Office: {BUSINESS.address}</p>

      {doc.paragraphs.map((paragraph, i) => (
        <p key={i}>{paragraph}</p>
      ))}

      <p>
        Please also review our <Link href="/refund-policy">Refund &amp; Cancellation Policy</Link>,{" "}
        <Link href="/privacy">Privacy Policy</Link>, and <Link href="/contact">Contact &amp; Grievance Redressal</Link>{" "}
        page.
      </p>
    </>
  );
}
