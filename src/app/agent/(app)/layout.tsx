import { redirect } from "next/navigation";
import { getSession } from "@/lib/auth";
import { db } from "@/lib/db";
import { AgentChrome } from "./AgentChrome";

export default async function AgentAppLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  const session = await getSession();
  if (!session || session.role !== "AGENT") redirect("/agent/login");

  const profile = await db.agentProfile.findUnique({ where: { userId: session.userId } });
  if (!profile) redirect("/agent/login");

  return (
    <AgentChrome name={profile.name ?? "Professional"} verificationStatus={profile.verificationStatus}>
      {children}
    </AgentChrome>
  );
}
