import dotenv from "dotenv";
import bcrypt from "bcryptjs";
import pg from "pg";

dotenv.config({ path: ".env.local" });
const { Pool } = pg;

const email = (process.env.BOOKAMIGO_ADMIN_EMAIL || "admin@bookamigo.dev").trim().toLowerCase();
const password = process.env.BOOKAMIGO_ADMIN_PASSWORD || "";
const projectRef = process.env.BOOKAMIGO_PROJECT_REF || "bndavxvdlrmfumiywbcs";
const databaseUrl = process.env.DATABASE_URL || "";

if (!password || password.length < 12) throw new Error("BOOKAMIGO_ADMIN_PASSWORD must be at least 12 characters.");
if (!databaseUrl.includes(projectRef)) throw new Error("Refusing: DATABASE_URL does not match the approved BOOKAMIGO project reference.");
if (email !== "admin@bookamigo.dev") throw new Error("Refusing an unapproved administrator email.");

const pool = new Pool({ connectionString: databaseUrl, max: 1 });
const existingResult = await pool.query('SELECT "id", "role" FROM public."User" WHERE lower("email") = $1 LIMIT 1', [email]);
const existing = existingResult.rows[0];
if (existing) {
  if (existing.role !== "ADMIN") throw new Error("Refusing to promote an existing non-admin account.");
  throw new Error("Administrator already exists; no password was changed.");
}

const adminId = crypto.randomUUID();
const client = await pool.connect();
try {
  await client.query("BEGIN");
  await client.query(
    'INSERT INTO public."User" ("id", "email", "name", "role", "passwordHash", "isSuspended", "isDeleted", "createdAt", "updatedAt") VALUES ($1, $2, $3, \'ADMIN\', $4, false, false, NOW(), NOW())',
    [adminId, email, "BookAmigo Administrator", await bcrypt.hash(password, 12)],
  );
  await client.query(
    'INSERT INTO public."AuditLog" ("id", "actorId", "action", "entity", "entityId", "targetType", "targetId", "reason") VALUES ($1, $2, $3, $4, $5, $6, $7, $8)',
    [crypto.randomUUID(), adminId, "ADMIN_PROVISIONED", "User", adminId, "User", adminId, "Owner-approved dedicated demo administrator provisioning"],
  );
  await client.query("COMMIT");
} catch (error) {
  await client.query("ROLLBACK");
  throw error;
} finally {
  client.release();
}

console.log(`Administrator provisioned: ${email}`);
await pool.end();
