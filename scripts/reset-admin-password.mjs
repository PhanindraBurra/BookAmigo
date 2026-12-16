import dotenv from "dotenv";
import bcrypt from "bcryptjs";
import pg from "pg";

dotenv.config({ path: ".env.local" });
const { Pool } = pg;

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

const pool = new Pool({ connectionString: databaseUrl, max: 1 });
const existingResult = await pool.query(
  'SELECT "id", "email", "role", "isSuspended", "isDeleted" FROM public."User" WHERE "id" = $1',
  [expectedId],
);
const existing = existingResult.rows[0];
if (!existing || existing.email?.trim().toLowerCase() !== expectedEmail) {
  throw new Error("Confirmed administrator account was not found with the expected ID and email.");
}
if (existing.role !== "ADMIN") throw new Error("Refusing: confirmed account is not ADMIN.");
if (existing.isDeleted || existing.isSuspended) throw new Error("Refusing: administrator account is deleted or suspended.");

const passwordHash = await bcrypt.hash(password, 12);
const client = await pool.connect();
try {
  await client.query("BEGIN");
  const update = await client.query(
    'UPDATE public."User" SET "passwordHash" = $1, "updatedAt" = NOW() WHERE "id" = $2 AND "email" = $3 AND "role" = \'ADMIN\' AND "isSuspended" = false AND "isDeleted" = false',
    [passwordHash, expectedId, expectedEmail],
  );
  if (update.rowCount !== 1) throw new Error("Administrator update was not applied exactly once.");
  await client.query(
    'INSERT INTO public."AuditLog" ("id", "actorId", "action", "entity", "entityId", "targetType", "targetId", "reason") VALUES ($1, $2, $3, $4, $5, $6, $7, $8)',
    [crypto.randomUUID(), expectedId, "ADMIN_PASSWORD_RESET", "User", expectedId, "User", expectedId, "Owner-approved administrator password reset"],
  );
  await client.query("COMMIT");
} catch (error) {
  await client.query("ROLLBACK");
  throw error;
} finally {
  client.release();
}

console.log("Administrator password reset completed for the approved account.");
await pool.end();
