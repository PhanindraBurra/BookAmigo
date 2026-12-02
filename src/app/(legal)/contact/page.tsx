import type { Metadata } from "next";
import { BUSINESS } from "@/lib/business";

export const metadata: Metadata = { title: "Contact Us — BookAmigo" };

export default function ContactPage() {
  return (
    <>
      <h1>Contact Us</h1>
      <p>Questions about a booking, a payment or your account? We&rsquo;re happy to help.</p>

      <h2>Support</h2>
      <ul>
        <li>
          Email: <a href={`mailto:${BUSINESS.supportEmail}`}>{BUSINESS.supportEmail}</a>
        </li>
        <li>
          Phone: <a href={`tel:${BUSINESS.supportPhone.replace(/\s/g, "")}`}>{BUSINESS.supportPhone}</a>
        </li>
        <li>Hours: {BUSINESS.supportHours}</li>
      </ul>
      <p>For a booking, include your booking number (shown at the top of the booking page) so we can help faster.</p>

      <h2>Registered office</h2>
      <p>
        {BUSINESS.legalName}
        <br />
        {BUSINESS.address}
      </p>

      <h2>Grievance officer</h2>
      <p>
        {BUSINESS.grievanceOfficer} &middot; {BUSINESS.supportEmail}
      </p>
    </>
  );
}
