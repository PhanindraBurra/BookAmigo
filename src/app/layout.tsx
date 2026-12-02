import type { Metadata, Viewport } from "next";
import "./globals.css";
import { ServiceWorkerRegister } from "./ServiceWorkerRegister";

export const metadata: Metadata = {
  metadataBase: new URL(
    process.env.NEXT_PUBLIC_SITE_URL ?? "https://bookamigo-web-production.up.railway.app"
  ),
  title: "BookAmigo — Trusted home & lifestyle services",
  description:
    "Find, compare and book verified nearby professionals for home and lifestyle services.",
  openGraph: {
    title: "BookAmigo",
    description: "Book with confidence. Connect with people. Create opportunity.",
    images: ["/logo-full.png"],
  },
  appleWebApp: {
    capable: true,
    statusBarStyle: "default",
    title: "BookAmigo",
  },
};

export const viewport: Viewport = {
  themeColor: "#173b67",
  width: "device-width",
  initialScale: 1,
};

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <html
      lang="en"
      className="h-full antialiased"
    >
      <body className="min-h-full flex flex-col font-sans">
        <ServiceWorkerRegister />
        {children}
      </body>
    </html>
  );
}
