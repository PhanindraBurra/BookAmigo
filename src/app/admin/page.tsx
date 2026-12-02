import { redirect } from "next/navigation";

// www.bookamigo.in/admin is the link given to admins. Signed-out visitors are
// sent to sign in (src/proxy.ts), admins (reviewers) to Agents, super admins
// to the dashboard.
export default function AdminIndexPage() {
  redirect("/admin/dashboard");
}
