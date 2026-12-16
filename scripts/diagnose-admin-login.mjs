import dotenv from "dotenv";
import { hashPassword, verifyPassword } from "../src/lib/auth.ts";
import { db } from "../src/lib/db.ts";

dotenv.config({ path: ".env.local" });

const expectedId = "cmxd44pxj0000sotbtbr64i0c";
const expectedEmail = "admin@bookamigo.dev";
const password = process.env.BOOKAMIGO_ADMIN_PASSWORD || "";
const projectRef = "bndavxvdlrmfumiywbcs";
const databaseUrl = process.env.DATABASE_URL || "";
const report = (name, passed) => console.log(`${name}: ${passed ? "PASS" : "FAIL"}`);

report("DATABASE_TARGET_MATCH", databaseUrl.includes(projectRef));
if (!databaseUrl.includes(projectRef)) throw new Error("DATABASE_URL does not target the approved BOOKAMIGO project.");
report("PASSWORD_FIELD_PRESENT", Boolean(password));
if (!password) throw new Error("Set BOOKAMIGO_ADMIN_PASSWORD in the process environment; never pass it as a command argument.");

const user = await db.user.findUnique({ where: { email: expectedEmail }, select: {
  id: true, email: true, role: true, isSuspended: true, isDeleted: true, passwordHash: true,
} });
report("USER_FOUND", Boolean(user));
report("EXPECTED_ACCOUNT_ID_MATCH", user?.id === expectedId);
report("ROLE_ALLOWED", user?.role === "ADMIN");
report("ACCOUNT_ACTIVE", Boolean(user && !user.isSuspended));
report("ACCOUNT_NOT_DELETED", Boolean(user && !user.isDeleted));
report("PASSWORD_HASH_PRESENT", Boolean(user?.passwordHash));
report("PASSWORD_HASH_FORMAT_VALID", Boolean(user?.passwordHash && /^\$2[aby]\$\d{2}\$/.test(user.passwordHash)));

const passwordMatches = Boolean(user?.passwordHash && await verifyPassword(password, user.passwordHash));
report("PASSWORD_COMPARE_PASSED", passwordMatches);
if (!passwordMatches) throw new Error("Password comparison failed for the confirmed administrator account.");

console.log("ADMIN_LOGIN_DIAGNOSTIC: PASS");
await db.$disconnect();
