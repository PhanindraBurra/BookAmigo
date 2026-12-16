import { hashPassword } from "../src/lib/auth.ts";
import { db } from "../src/lib/db.ts";

const expectedId = "cmxd44pxj0000sotbtbr64i0c";
const expectedEmail = "admin@bookamigo.dev";
const email = (process.env.BOOKAMIGO_ADMIN_EMAIL || "").trim().toLowerCase();
const password = process.env.BOOKAMIGO_ADMIN_PASSWORD || "";
const projectRef = process.env.BOOKAMIGO_PROJECT_REF || "bndavxvdlrmfumiywbcs";
const databaseUrl = process.env.DATABASE_URL || "";

if (email !== expectedEmail) throw new Error("Refusing an unapproved administrator email.");
if (!databaseUrl.includes(projectRef)) throw new Error("Refusing: DATABASE_URL does not match the approved BOOKAMIGO project reference.");
if (password.length < 12 || !/[A-Z]/.test(password) || !/[a-z]/.test(password) || !/[0-9]/.test(password)) {
  throw new Error("Password must be at least 12 characters and include upper, lower and numeric characters.");
}

const existing = await db.user.findUnique({ where: { id: expectedId } });
if (!existing || existing.email?.trim().toLowerCase() !== expectedEmail) {
  throw new Error("Confirmed administrator account was not found with the expected ID and email.");
}
if (existing.role !== "ADMIN") throw new Error("Refusing: confirmed account is not ADMIN.");
if (existing.isDeleted || existing.isSuspended) throw new Error("Refusing: administrator account is deleted or suspended.");

await db.$transaction(async (tx) => {
  await tx.user.update({ where: { id: expectedId }, data: { passwordHash: await hashPassword(password) } });
  await tx.auditLog.create({
    data: {
      actorId: expectedId,
      action: "ADMIN_PASSWORD_RESET",
      entity: "User",
      entityId: expectedId,
      targetType: "User",
      targetId: expectedId,
      reason: "Owner-approved administrator password reset",
    },
  });
});

console.log("Administrator password reset completed for the approved account.");
await db.$disconnect();
