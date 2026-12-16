import { hashPassword } from "../src/lib/auth.ts";
import { db } from "../src/lib/db.ts";

const email = (process.env.BOOKAMIGO_ADMIN_EMAIL || "admin@bookamigo.dev").trim().toLowerCase();
const password = process.env.BOOKAMIGO_ADMIN_PASSWORD || "";
const projectRef = process.env.BOOKAMIGO_PROJECT_REF || "bndavxvdlrmfumiywbcs";
const databaseUrl = process.env.DATABASE_URL || "";

if (!password || password.length < 12) throw new Error("BOOKAMIGO_ADMIN_PASSWORD must be at least 12 characters.");
if (!databaseUrl.includes(projectRef)) throw new Error("Refusing: DATABASE_URL does not match the approved BOOKAMIGO project reference.");
if (email !== "admin@bookamigo.dev") throw new Error("Refusing an unapproved administrator email.");

const existing = await db.user.findUnique({ where: { email } });
if (existing) {
  if (existing.role !== "ADMIN") throw new Error("Refusing to promote an existing non-admin account.");
  throw new Error("Administrator already exists; no password was changed.");
}

const admin = await db.$transaction(async (tx) => {
  const created = await tx.user.create({
    data: { email, name: "BookAmigo Administrator", role: "ADMIN", passwordHash: await hashPassword(password) },
  });
  await tx.auditLog.create({
    data: { actorId: created.id, action: "ADMIN_PROVISIONED", entity: "User", entityId: created.id, targetType: "User", targetId: created.id, reason: "Owner-approved dedicated demo administrator provisioning" },
  });
  return created;
});

console.log(`Administrator provisioned: ${admin.email}`);
await db.$disconnect();
