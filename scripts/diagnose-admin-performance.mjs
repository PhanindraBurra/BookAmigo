import dotenv from "dotenv";
import pg from "pg";
import { performance } from "node:perf_hooks";

dotenv.config({ path: ".env.local", quiet: true });
const { Pool } = pg;
const projectRef = "bndavxvdlrmfumiywbcs";
const databaseUrl = process.env.DATABASE_URL || "";
if (!databaseUrl.includes(projectRef)) throw new Error("DATABASE_TARGET_MATCH: FAIL");
const pool = new Pool({ connectionString: databaseUrl, max: 4 });

async function timed(name, query, params = []) {
  const started = performance.now();
  await pool.query(query, params);
  const milliseconds = Math.round((performance.now() - started) * 100) / 100;
  console.log(`${name}: ${milliseconds} ms`);
  return milliseconds;
}

try {
  await timed("DATABASE_CONNECTION", "SELECT 1");
  await timed("DASHBOARD_CUSTOMERS", 'SELECT count(*) FROM public."User" WHERE "role" = $1', ["CUSTOMER"]);
  await timed("DASHBOARD_APPROVED_PROFESSIONALS", 'SELECT count(*) FROM public."AgentProfile" WHERE "verificationStatus" = $1', ["APPROVED"]);
  await timed("DASHBOARD_BOOKINGS", 'SELECT count(*) FROM public."Booking"');
  await timed("DASHBOARD_ACTIVE_BOOKINGS", 'SELECT count(*) FROM public."Booking" WHERE "status" IN (\'PENDING\', \'PENDING_PAYMENT\', \'AWAITING_AGENT\', \'ACCEPTED\', \'CONFIRMED\', \'ASSIGNED\', \'IN_PROGRESS\', \'DISPUTED\')');
  await timed("DASHBOARD_RECENT_BOOKINGS", 'SELECT "id", "createdAt", "status", "totalAmount", "serviceId", "customerId" FROM public."Booking" ORDER BY "createdAt" DESC LIMIT 6');
  await timed("DASHBOARD_PARALLEL_WARM", 'SELECT count(*) FROM public."Booking"');
  await timed("DASHBOARD_PARALLEL_WARM", 'SELECT count(*) FROM public."Booking"');
  console.log("ADMIN_PERFORMANCE_DIAGNOSTIC: PASS");
} catch {
  console.log("ADMIN_PERFORMANCE_DIAGNOSTIC: BLOCKED_DATABASE_CONNECTION");
  process.exitCode = 2;
} finally {
  await pool.end();
}
