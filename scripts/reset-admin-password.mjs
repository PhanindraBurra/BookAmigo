import dotenv from "dotenv";
import bcrypt from "bcryptjs";
import pg from "pg";

dotenv.config({ path: ".env.local", quiet: true });
const { Pool } = pg;
const expectedId = "cmxd44pxj0000sotbtbr64i0c";
const expectedEmail = "admin@bookamigo.dev";
const projectRef = "bndavxvdlrmfumiywbcs";
const password = process.env.BOOKAMIGO_ADMIN_PASSWORD || "";
const confirmation = process.env.BOOKAMIGO_ADMIN_PASSWORD_CONFIRM || "";
const databaseUrl = process.env.DATABASE_URL || "";
const report = (name, value) => console.log(`${name}: ${value}`);

let pool;
try {
  const targetMatches = databaseUrl.includes(projectRef);
  report("DATABASE_TARGET_MATCH", targetMatches ? "PASS" : "FAIL");
  if (!targetMatches) throw new Error("DATABASE_TARGET_MATCH");
  if (!password || password !== confirmation) {
    report("PASSWORD_CONFIRMATION", "FAIL");
    throw new Error("PASSWORD_CONFIRMATION");
  }
  if (password.length < 12 || !/[A-Z]/.test(password) || !/[a-z]/.test(password) || !/[0-9]/.test(password)) {
    report("PASSWORD_CONFIRMATION", "FAIL");
    throw new Error("PASSWORD_POLICY");
  }
  report("PASSWORD_CONFIRMATION", "PASS");
  pool = new Pool({ connectionString: databaseUrl, max: 1 });
  try {
    await pool.query("SELECT 1");
  } catch {
    report("DATABASE_CONNECTION", "FAIL");
    throw new Error("DATABASE_CONNECTION");
  }
  report("DATABASE_CONNECTION", "PASS");

  const account = (await pool.query(
    'SELECT "id", "email", "role", "isSuspended", "isDeleted" FROM public."User" WHERE "id" = $1 AND lower("email") = $2',
    [expectedId, expectedEmail],
  )).rows[0];
  const accountVerified = Boolean(account && account.role === "ADMIN" && !account.isSuspended && !account.isDeleted);
  report("ADMIN_ACCOUNT_VERIFIED", accountVerified ? "PASS" : "FAIL");
  if (!accountVerified) throw new Error("ADMIN_ACCOUNT_VERIFIED");

  const generatedHash = await bcrypt.hash(password, 12);
  const generatedMatches = await bcrypt.compare(password, generatedHash);
  report("GENERATED_HASH_COMPARISON", generatedMatches ? "PASS" : "FAIL");
  if (!generatedMatches) throw new Error("GENERATED_HASH_COMPARISON");

  const client = await pool.connect();
  try {
    await client.query("BEGIN");
    const update = await client.query(
      'UPDATE public."User" SET "passwordHash" = $1, "updatedAt" = NOW() WHERE "id" = $2 AND lower("email") = $3 AND "role" = \'ADMIN\' AND "isSuspended" = false AND "isDeleted" = false',
      [generatedHash, expectedId, expectedEmail],
    );
    report("UPDATED_ROW_COUNT", update.rowCount);
    if (update.rowCount !== 1) throw new Error("UPDATED_ROW_COUNT");
    await client.query(
      'INSERT INTO public."AuditLog" ("id", "actorId", "action", "entity", "entityId", "targetType", "targetId", "reason") VALUES ($1, $2, $3, $4, $5, $6, $7, $8)',
      [crypto.randomUUID(), expectedId, "ADMIN_PASSWORD_RESET", "User", expectedId, "User", expectedId, "Owner-approved administrator password reset"],
    );
    await client.query("COMMIT");
    report("TRANSACTION_COMMITTED", "PASS");
  } catch (error) {
    await client.query("ROLLBACK").catch(() => {});
    throw error;
  } finally {
    client.release();
  }

  const persisted = (await pool.query(
    'SELECT "passwordHash" FROM public."User" WHERE "id" = $1 AND lower("email") = $2',
    [expectedId, expectedEmail],
  )).rows[0];
  const persistedMatches = Boolean(persisted?.passwordHash && await bcrypt.compare(password, persisted.passwordHash));
  report("PERSISTED_HASH_COMPARISON", persistedMatches ? "PASS" : "FAIL");
  if (!persistedMatches) throw new Error("PERSISTED_HASH_COMPARISON");
  report("ADMIN_PASSWORD_RESET", "SUCCESS");
} catch (error) {
  if (String(error?.message) === "DATABASE_TARGET_MATCH") report("DATABASE_CONNECTION", "NOT_RUN");
  if (String(error?.message) !== "DATABASE_CONNECTION") report("ADMIN_PASSWORD_RESET", "FAIL");
  else report("ADMIN_PASSWORD_RESET", "BLOCKED_DATABASE_CONNECTION");
  process.exitCode = 1;
} finally {
  await pool?.end().catch(() => {});
}
