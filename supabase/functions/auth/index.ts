// Supabase Edge Functions adapter for BookAmigo authentication & onboarding.
import { createClient } from "https://esm.sh/@supabase/supabase-js@2";
import bcrypt from "https://esm.sh/bcryptjs@3.0.3";
import { createRemoteJWKSet, SignJWT, jwtVerify } from "https://esm.sh/jose@6.2.4";

type Role = "CUSTOMER" | "AGENT";
// Bump this release identifier whenever the auth function source changes.
export const AUTH_BUILD_ID = "auth-route-v17-optional-email-and-voice-bio";
const CURRENT_LEGAL_VERSION = "2027-01-01";
function validateStrongPasswordPolicy(password: unknown): string | null {
  if (typeof password !== "string" || password.length < 8 || password.length > 128) {
    return "Password must be 8–128 characters long.";
  }
  if (!/[A-Z]/.test(password) || !/[a-z]/.test(password) || !/\d/.test(password) || !/[^A-Za-z0-9\s]/.test(password)) {
    return "Password must include uppercase, lowercase, number, and special character.";
  }
  return null;
}
type User = {
  id: string;
  email: string | null;
  phone: string | null;
  firebaseUid: string | null;
  passwordHash: string | null;
  name: string | null;
  role: string;
  isSuspended: boolean;
  isDeleted: boolean;
  AgentProfile?: { status: string } | { status: string }[] | null;
};

const DEFAULT_TERMS_VERSION = "2027-01-01";
const USER_SELECT = "id,email,phone,firebaseUid,passwordHash,name,role,isSuspended,isDeleted,AgentProfile(status)";

const json = (body: Record<string, unknown>, status = 200) =>
  new Response(JSON.stringify({ ...body, buildId: AUTH_BUILD_ID }), {
    status,
    headers: { "content-type": "application/json", "x-bookamigo-build": AUTH_BUILD_ID },
  });

const env = (name: string) => {
  const value = Deno.env.get(name);
  if (!value) throw new Error(`Missing ${name}`);
  return value;
};

const client = () =>
  createClient(env("SUPABASE_URL"), env("SUPABASE_SERVICE_ROLE_KEY"), {
    auth: { autoRefreshToken: false, persistSession: false },
  });

const generateId = () => crypto.randomUUID().replace(/-/g, "");
const parseBool = (value: unknown) => value === true || value === "true";
const parseRole = (value: unknown): Role | null =>
  value === "CUSTOMER" || value === "AGENT" ? value : null;
const extractAgentStatus = (user: User): string | null => {
  const profile = Array.isArray(user.AgentProfile) ? user.AgentProfile[0] ?? null : user.AgentProfile ?? null;
  return profile?.status ?? null;
};

async function authRateLimit(account: string, request: Request) {
  const ip = request.headers.get("x-forwarded-for")?.split(",")[0]?.trim() ?? "unknown";
  const digest = async (value: string) => {
    const bytes = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value));
    return Array.from(new Uint8Array(bytes))
      .map((byte) => byte.toString(16).padStart(2, "0"))
      .join("");
  };
  const { data, error } = await client().rpc("bookamigo_check_auth_rate_limit", {
    p_account_key: await digest(account.trim().toLowerCase()),
    p_ip_key: await digest(ip),
    p_window_seconds: 60,
    p_account_max: 10,
    p_ip_max: 30,
  });
  if (error) throw error;
  return data === true;
}

const sessionKey = () => new TextEncoder().encode(env("JWT_SECRET"));
const firebaseProjectId = () => env("FIREBASE_PROJECT_ID");
const firebaseKeys = () =>
  createRemoteJWKSet(
    new URL("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com"),
  );

const publicUser = (user: User, token: string, refreshToken: string) => ({
  token,
  refreshToken,
  user: {
    id: user.id,
    email: user.email,
    phone: user.phone,
    name: user.name,
    role: user.role,
    agentStatus: extractAgentStatus(user),
  },
});

async function sign(user: User, expiration: string, kind: "access" | "refresh") {
  return new SignJWT({ role: user.role, isSuspended: user.isSuspended, kind })
    .setProtectedHeader({ alg: "HS256" })
    .setSubject(user.id)
    .setIssuedAt()
    .setExpirationTime(expiration)
    .sign(sessionKey());
}

async function verify(token: string, expectedKind?: "access" | "refresh") {
  const result = await jwtVerify(token, sessionKey(), { algorithms: ["HS256"] });
  if (
    typeof result.payload.sub !== "string" ||
    !result.payload.role ||
    (result.payload.kind !== "access" && result.payload.kind !== "refresh") ||
    (expectedKind && result.payload.kind !== expectedKind)
  ) {
    throw new Error("Invalid session payload.");
  }
  return {
    userId: result.payload.sub,
    role: result.payload.role as Role,
    isSuspended: Boolean(result.payload.isSuspended),
    kind: result.payload.kind as "access" | "refresh",
  };
}

async function tokenHash(token: string) {
  const bytes = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(token));
  return Array.from(new Uint8Array(bytes))
    .map((byte) => byte.toString(16).padStart(2, "0"))
    .join("");
}

async function refreshRpc(name: string, args: Record<string, unknown>) {
  const { data, error } = await client().rpc(name, args);
  if (error) throw error;
  return data;
}

async function rotateRefreshSession(
  oldToken: string,
  userId: string,
  newId: string,
  newHash: string,
  newExpiresAt: string,
) {
  const oldHash = await tokenHash(oldToken);
  const { data: current, error: fetchErr } = await client()
    .from("BookAmigoRefreshSession")
    .select("id,userId,familyId,rotatedAt,revokedAt,expiresAt")
    .eq("tokenHash", oldHash)
    .maybeSingle();
  if (fetchErr) throw fetchErr;
  if (!current || current.userId !== userId) {
    throw new Error("REFRESH_NOT_FOUND");
  }
  const nowIso = new Date().toISOString();
  if (current.revokedAt || current.rotatedAt || new Date(current.expiresAt).getTime() <= Date.now()) {
    await client()
      .from("BookAmigoRefreshSession")
      .update({ revokedAt: nowIso, revocationReason: "REFRESH_REPLAY" })
      .eq("familyId", current.familyId)
      .is("revokedAt", null);
    throw new Error("REFRESH_REPLAY");
  }

  // Insert the replacement row before linking replacedById to satisfy the self-referential FK.
  await refreshRpc("bookamigo_create_refresh_session", {
    p_id: newId,
    p_user_id: userId,
    p_family_id: current.familyId,
    p_token_hash: newHash,
    p_expires_at: newExpiresAt,
  });

  const { data: rotated, error: rotateErr } = await client()
    .from("BookAmigoRefreshSession")
    .update({ rotatedAt: nowIso, replacedById: newId })
    .eq("id", current.id)
    .is("rotatedAt", null)
    .is("revokedAt", null)
    .select("id");
  if (rotateErr || !rotated?.length) {
    await client()
      .from("BookAmigoRefreshSession")
      .update({ revokedAt: nowIso, revocationReason: "REFRESH_REPLAY" })
      .eq("familyId", current.familyId)
      .is("revokedAt", null);
    throw new Error("REFRESH_REPLAY");
  }
}

async function issuePair(user: User, previousRefreshToken?: string) {
  const access = await sign(user, "15m", "access");
  const refresh = await sign(user, "30d", "refresh");
  const id = crypto.randomUUID();
  const expiresAt = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000).toISOString();
  const newHash = await tokenHash(refresh);
  if (previousRefreshToken) {
    await rotateRefreshSession(previousRefreshToken, user.id, id, newHash, expiresAt);
  } else {
    await refreshRpc("bookamigo_create_refresh_session", {
      p_id: id,
      p_user_id: user.id,
      p_family_id: crypto.randomUUID(),
      p_token_hash: newHash,
      p_expires_at: expiresAt,
    });
  }
  return publicUser(user, access, refresh);
}

async function userById(id: string) {
  const { data, error } = await client().from("User").select(USER_SELECT).eq("id", id).maybeSingle();
  if (error) throw error;
  return data as User | null;
}

async function ensureCustomerProfile(userId: string, name: string | null, phone: string | null) {
  const existing = await client().from("CustomerProfile").select("id").eq("userId", userId).maybeSingle();
  if (existing.error) throw existing.error;
  if (!existing.data) {
    const now = new Date().toISOString();
    const { error } = await client().from("CustomerProfile").insert({
      id: generateId(),
      userId,
      name,
      phone,
      updatedAt: now,
    });
    if (error) throw error;
  }
}

async function recordTermsConsent(
  userId: string,
  termsVersion: string,
  marketingConsent: boolean,
  channel: string,
) {
  const now = new Date().toISOString();
  const { error: auditErr } = await client().from("AuditLog").insert({
    id: generateId(),
    actorId: userId,
    action: "TERMS_ACCEPTED",
    entity: "User",
    entityId: userId,
    targetType: "LegalConsent",
    targetId: termsVersion,
    metadata: {
      termsVersion,
      privacyVersion: termsVersion,
      acceptedAt: now,
      marketingConsent,
      channel,
    },
  });
  if (auditErr) throw auditErr;

  const existingPref = await client()
    .from("NotificationPreference")
    .select("id")
    .eq("userId", userId)
    .maybeSingle();
  if (!existingPref.error && !existingPref.data) {
    await client().from("NotificationPreference").insert({
      id: generateId(),
      userId,
      bookingUpdates: true,
      chatMessages: true,
      marketing: marketingConsent,
      updatedAt: now,
    });
  } else if (!existingPref.error && existingPref.data) {
    await client()
      .from("NotificationPreference")
      .update({ marketing: marketingConsent, updatedAt: now })
      .eq("userId", userId);
  }
}

function roleMismatchResponse(actualRole: string) {
  const expectedLabel = actualRole === "AGENT" ? "Service Professional" : "Customer";
  return json(
    {
      ok: false,
      error: {
        code: "ROLE_MISMATCH",
        message: `This account is registered as a ${expectedLabel}. Please select ${expectedLabel} to sign in.`,
      },
    },
    403,
  );
}

function normalizePhoneIdentifier(raw: string): { normalized: string; candidates: string[] } | null {
  const cleaned = raw.trim().replace(/[\s\-()]/g, "");
  if (/^\d{10}$/.test(cleaned)) {
    return { normalized: `+91${cleaned}`, candidates: [`+91${cleaned}`, cleaned] };
  }
  if (/^91\d{10}$/.test(cleaned)) {
    const local = cleaned.slice(2);
    return { normalized: `+${cleaned}`, candidates: [`+${cleaned}`, cleaned, local] };
  }
  if (/^\+[1-9]\d{6,14}$/.test(cleaned)) {
    const candidates = cleaned.startsWith("+91") && cleaned.length === 13
      ? [cleaned, cleaned.slice(3)]
      : [cleaned];
    return { normalized: cleaned, candidates };
  }
  return null;
}

async function emailLogin(body: { identifier?: unknown; email?: unknown; phone?: unknown; password?: unknown; role?: unknown }, request: Request) {
  const rawIdentifier =
    typeof body.identifier === "string" && body.identifier.trim()
      ? body.identifier.trim()
      : typeof body.email === "string" && body.email.trim()
      ? body.email.trim()
      : typeof body.phone === "string" && body.phone.trim()
      ? body.phone.trim()
      : "";
  if (!rawIdentifier || typeof body.password !== "string" || !body.password) {
    return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "Email or mobile number and password are required." } }, 400);
  }
  const requestedRole = body.role === undefined ? null : parseRole(body.role);
  if (body.role !== undefined && !requestedRole) {
    return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "Valid account role is required." } }, 400);
  }
  const isEmail = rawIdentifier.includes("@");
  const normalizedEmail = isEmail ? rawIdentifier.toLowerCase() : null;
  const phoneLookup = isEmail ? null : normalizePhoneIdentifier(rawIdentifier);
  if (!isEmail && !phoneLookup) {
    return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "Please enter a valid email address or 10-digit mobile number." } }, 400);
  }
  const rateLimitKey = normalizedEmail ?? phoneLookup!.normalized;
  if (!(await authRateLimit(rateLimitKey, request))) {
    return json({ ok: false, error: { code: "RATE_LIMITED", message: "Too many sign-in attempts. Please try again shortly." } }, 429);
  }
  const lookup = isEmail
    ? await client().from("User").select(USER_SELECT).eq("email", normalizedEmail).maybeSingle()
    : await client().from("User").select(USER_SELECT).in("phone", phoneLookup!.candidates).limit(1).maybeSingle();
  if (lookup.error) throw lookup.error;
  const user = lookup.data as User | null;
  if (!user || user.isDeleted) {
    return json({ ok: false, error: { code: "UNAUTHORIZED", message: "Invalid email/mobile number or password." } }, 401);
  }
  if (!user.passwordHash) {
    return json({ ok: false, error: { code: "UNAUTHORIZED", message: "No password is set for this account yet. Sign in with Mobile OTP instead." } }, 401);
  }
  if (!(await bcrypt.compare(body.password, user.passwordHash))) {
    return json({ ok: false, error: { code: "UNAUTHORIZED", message: "Invalid email/mobile number or password." } }, 401);
  }
  if (user.isSuspended) {
    return json({ ok: false, error: { code: "FORBIDDEN", message: "This account has been suspended." } }, 403);
  }
  if (user.role === "ADMIN") {
    return json({ ok: false, error: { code: "FORBIDDEN", message: "Admin accounts cannot sign in via the mobile app." } }, 403);
  }
  if (requestedRole && user.role !== requestedRole) {
    return roleMismatchResponse(user.role);
  }
  if (user.role === "AGENT" && extractAgentStatus(user) !== "APPROVED") {
    return json({ ok: false, error: { code: "FORBIDDEN", message: "Professional account is not approved." } }, 403);
  }
  if (user.role === "CUSTOMER") {
    await ensureCustomerProfile(user.id, user.name, user.phone);
  }
  return json({ ok: true, data: await issuePair(user) });
}

async function checkRegisterAvailability(body: Record<string, unknown>, request: Request) {
  const emailRaw = typeof body.email === "string" ? body.email.trim().toLowerCase() : "";
  const password = typeof body.password === "string" ? body.password : "";
  const name = typeof body.name === "string" ? body.name.trim() : "";
  const phoneRaw = typeof body.phone === "string" ? body.phone.trim() : "";
  const phoneNorm = normalizePhoneIdentifier(phoneRaw);
  const role = body.role === undefined ? "CUSTOMER" : parseRole(body.role);
  const termsAccepted = parseBool(body.termsAccepted);

  if (!name || name.length > 100) {
    return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "Please enter your full name." } }, 400);
  }
  if (emailRaw && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(emailRaw)) {
    return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "Please enter a valid email address." } }, 400);
  }
  if (!phoneNorm) {
    return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "Please enter a valid 10-digit mobile number." } }, 400);
  }
  if (password.length < 8 || password.length > 128) {
    return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "Password must be between 8 and 128 characters." } }, 400);
  }
  if (!role) {
    return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "Valid account role is required." } }, 400);
  }
  if (!termsAccepted) {
    return json({ ok: false, error: { code: "TERMS_REQUIRED", message: "Please read and accept the Terms & Conditions and Privacy Policy to continue." } }, 400);
  }
  if (!(await authRateLimit(`regcheck:${emailRaw || phoneNorm.normalized}`, request))) {
    return json({ ok: false, error: { code: "RATE_LIMITED", message: "Too many sign-up attempts. Please try again shortly." } }, 429);
  }

  if (emailRaw) {
    const existingEmail = await client().from("User").select("id").eq("email", emailRaw).maybeSingle();
    if (existingEmail.error) throw existingEmail.error;
    if (existingEmail.data) {
      return json({ ok: false, error: { code: "CONFLICT", message: "An account with this email already exists." } }, 409);
    }
  }
  const existingPhone = await client()
    .from("User")
    .select("id,email,passwordHash")
    .in("phone", phoneNorm.candidates)
    .limit(1)
    .maybeSingle();
  if (existingPhone.error) throw existingPhone.error;
  if (existingPhone.data && (existingPhone.data.email || existingPhone.data.passwordHash)) {
    return json({ ok: false, error: { code: "CONFLICT", message: "An account with this mobile number already exists. Please sign in instead." } }, 409);
  }
  return json({ ok: true, data: { available: true, normalizedPhone: phoneNorm.normalized } });
}

async function emailRegister(body: Record<string, unknown>, request: Request) {
  const emailRaw = typeof body.email === "string" ? body.email.trim().toLowerCase() : "";
  const password = typeof body.password === "string" ? body.password : "";
  const name = typeof body.name === "string" ? body.name.trim() : "";
  const phoneRaw = typeof body.phone === "string" ? body.phone.trim() : "";
  const firebaseIdToken =
    typeof body.firebaseIdToken === "string" && body.firebaseIdToken.trim()
      ? body.firebaseIdToken.trim()
      : typeof body.idToken === "string" && body.idToken.trim()
      ? body.idToken.trim()
      : "";
  const role = body.role === undefined ? "CUSTOMER" : parseRole(body.role);
  const termsAccepted = parseBool(body.termsAccepted);
  const termsVersion =
    typeof body.termsVersion === "string" && body.termsVersion.trim()
      ? body.termsVersion.trim().slice(0, 32)
      : DEFAULT_TERMS_VERSION;
  const marketingConsent = parseBool(body.marketingConsent);

  if (emailRaw && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(emailRaw)) {
    return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "Please enter a valid email address." } }, 400);
  }
  if (!emailRaw && !phoneRaw && !firebaseIdToken) {
    return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "Please enter your mobile number or email address." } }, 400);
  }
  if (password.length < 8 || password.length > 128) {
    return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "Password must be between 8 and 128 characters." } }, 400);
  }
  if (!name || name.length > 100) {
    return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "Please enter your full name." } }, 400);
  }
  if (!role) {
    return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "Valid account role is required." } }, 400);
  }
  if (!termsAccepted) {
    return json(
      { ok: false, error: { code: "TERMS_REQUIRED", message: "Please read and accept the Terms & Conditions and Privacy Policy to continue." } },
      400,
    );
  }
  const phoneNorm = phoneRaw ? normalizePhoneIdentifier(phoneRaw) : null;
  if (phoneRaw && !phoneNorm) {
    return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "Please enter a valid mobile number." } }, 400);
  }
  if (!(await authRateLimit(emailRaw || phoneNorm?.normalized || "register", request))) {
    return json({ ok: false, error: { code: "RATE_LIMITED", message: "Too many sign-in attempts. Please try again shortly." } }, 429);
  }

  let verifiedFirebase: { uid: string; phone: string } | null = null;
  if (firebaseIdToken) {
    try {
      verifiedFirebase = await verifyFirebaseIdToken(firebaseIdToken);
    } catch {
      return json({ ok: false, error: { code: "UNAUTHORIZED", message: "Invalid or expired OTP verification. Please verify your mobile number again." } }, 401);
    }
    if (phoneNorm && verifiedFirebase.phone !== phoneNorm.normalized) {
      return json({ ok: false, error: { code: "PHONE_MISMATCH", message: "The OTP-verified phone number does not match the phone number you entered." } }, 409);
    }
  }
  const finalPhone = verifiedFirebase?.phone ?? phoneNorm?.normalized ?? null;
  const finalPhoneCandidates = finalPhone
    ? (normalizePhoneIdentifier(finalPhone)?.candidates ?? [finalPhone])
    : [];

  if (emailRaw) {
    const existing = await client().from("User").select("id").eq("email", emailRaw).maybeSingle();
    if (existing.error) throw existing.error;
    if (existing.data) {
      return json({ ok: false, error: { code: "CONFLICT", message: "An account with this email already exists." } }, 409);
    }
  }

  let upgradeUserId: string | null = null;
  if (finalPhoneCandidates.length > 0) {
    const existingPhone = await client()
      .from("User")
      .select("id,email,passwordHash,firebaseUid,role,isDeleted")
      .in("phone", finalPhoneCandidates)
      .limit(1)
      .maybeSingle();
    if (existingPhone.error) throw existingPhone.error;
    if (existingPhone.data) {
      const row = existingPhone.data as { id: string; email: string | null; passwordHash: string | null; firebaseUid: string | null; role: string; isDeleted: boolean };
      const canUpgradeOtpOnlyCustomer =
        !row.isDeleted &&
        row.role === role &&
        !row.email &&
        !row.passwordHash &&
        Boolean(verifiedFirebase && (!row.firebaseUid || row.firebaseUid === verifiedFirebase.uid));
      if (canUpgradeOtpOnlyCustomer) {
        upgradeUserId = row.id;
      } else {
        return json({ ok: false, error: { code: "CONFLICT", message: "An account with this mobile number already exists. Please sign in instead." } }, 409);
      }
    }
  }

  const now = new Date().toISOString();
  const passwordHash = await bcrypt.hash(password, 12);
  let user: User;
  if (upgradeUserId) {
    const updated = await client()
      .from("User")
      .update({
        email: emailRaw || null,
        phone: finalPhone,
        firebaseUid: verifiedFirebase?.uid ?? null,
        name,
        passwordHash,
        updatedAt: now,
      })
      .eq("id", upgradeUserId)
      .select(USER_SELECT)
      .single();
    if (updated.error) throw updated.error;
    user = updated.data as unknown as User;
    if (role === "CUSTOMER") {
      await ensureCustomerProfile(user.id, name, finalPhone);
      await client().from("CustomerProfile").update({ name, phone: finalPhone, updatedAt: now }).eq("userId", user.id);
    }
  } else {
    const userId = generateId();
    const created = await client()
      .from("User")
      .insert({
        id: userId,
        email: emailRaw || null,
        ...(finalPhone ? { phone: finalPhone } : {}),
        ...(verifiedFirebase?.uid ? { firebaseUid: verifiedFirebase.uid } : {}),
        name,
        role,
        passwordHash,
        isSuspended: false,
        isDeleted: false,
        updatedAt: now,
      })
      .select(USER_SELECT)
      .single();
    if (created.error) {
      if ((created.error as { code?: string }).code === "23505") {
        return json({ ok: false, error: { code: "CONFLICT", message: "An account with this email or mobile number already exists." } }, 409);
      }
      throw created.error;
    }
    user = created.data as unknown as User;

    if (role === "CUSTOMER") {
      const profileErr = await client().from("CustomerProfile").insert({
        id: generateId(),
        userId,
        name,
        ...(finalPhone ? { phone: finalPhone } : {}),
        updatedAt: now,
      });
      if (profileErr.error) throw profileErr.error;
    } else {
      const agentErr = await client().from("AgentProfile").insert({
        id: generateId(),
        userId,
        name,
        status: "PENDING",
        verificationStatus: "PENDING",
        updatedAt: now,
      });
      if (agentErr.error) throw agentErr.error;
    }
  }

  await recordTermsConsent(
    user.id,
    termsVersion,
    marketingConsent,
    verifiedFirebase ? "MOBILE_OTP_PASSWORD_REGISTER" : "MOBILE_EMAIL_REGISTER",
  );

  if (role === "AGENT") {
    return json(
      {
        ok: true,
        data: {
          pendingApproval: true,
          message: "Your professional account was created and is pending admin approval.",
          user: {
            id: user.id,
            email: user.email,
            phone: user.phone,
            name: user.name,
            role: user.role,
            agentStatus: "PENDING",
          },
        },
      },
      201,
    );
  }
  return json({ ok: true, data: await issuePair(user) }, 201);
}

async function session(token: string | null) {
  if (!token) return json({ ok: false, error: { code: "UNAUTHORIZED", message: "Authentication token is required." } }, 401);
  try {
    const claims = await verify(token, "refresh");
    const user = await userById(claims.userId);
    const agentStatus = user?.role === "AGENT" ? extractAgentStatus(user) : null;
    if (!user || user.isDeleted || user.isSuspended || (user.role === "AGENT" && agentStatus === "SUSPENDED")) {
      return json({ ok: false, error: { code: "UNAUTHORIZED", message: "Account is inactive or suspended." } }, 401);
    }
    return json({ ok: true, data: await issuePair(user, token) });
  } catch {
    return json({ ok: false, error: { code: "UNAUTHORIZED", message: "Invalid or expired refresh session." } }, 401);
  }
}

async function currentProfile(token: string | null) {
  if (!token) return json({ ok: false, error: { code: "UNAUTHORIZED", message: "Authentication token is required." } }, 401);
  try {
    const claims = await verify(token, "access");
    const user = await userById(claims.userId);
    if (!user || user.isDeleted || user.isSuspended) {
      return json({ ok: false, error: { code: "UNAUTHORIZED", message: "Account is inactive or suspended." } }, 401);
    }
    return json({
      ok: true,
      data: {
        user: {
          id: user.id,
          email: user.email,
          phone: user.phone,
          name: user.name,
          role: user.role,
          agentStatus: extractAgentStatus(user),
        },
      },
    });
  } catch {
    return json({ ok: false, error: { code: "UNAUTHORIZED", message: "Invalid or expired session." } }, 401);
  }
}

async function logout(token: string | null) {
  if (!token) return json({ ok: true, data: { signedOut: true } });
  try {
    let claims: { userId: string; role: Role } | null = null;
    try {
      claims = await verify(token, "refresh");
      await refreshRpc("bookamigo_revoke_refresh_session", {
        p_token_hash: await tokenHash(token),
        p_reason: "LOGOUT",
      });
    } catch {
      claims = await verify(token, "access").catch(() => null);
    }
    if (claims?.userId && claims.role === "AGENT") {
      const nowIso = new Date().toISOString();
      await client()
        .from("AgentProfile")
        .update({ isOnline: false, availabilityUpdatedAt: nowIso, updatedAt: nowIso })
        .eq("userId", claims.userId);
    }
  } catch {
    /* local logout remains safe if the server session is already invalid */
  }
  return json({ ok: true, data: { signedOut: true } });
}

async function verifyFirebaseIdToken(idToken: string) {
  const projectId = firebaseProjectId();
  const { payload } = await jwtVerify(idToken, firebaseKeys(), {
    algorithms: ["RS256"],
    issuer: `https://securetoken.google.com/${projectId}`,
    audience: projectId,
  });
  const uid = typeof payload.sub === "string" && payload.sub.length <= 128 ? payload.sub : "";
  const phone = typeof payload.phone_number === "string" ? payload.phone_number : "";
  const firebase = payload.firebase && typeof payload.firebase === "object" ? (payload.firebase as Record<string, unknown>) : {};
  if (!uid || !phone || firebase.sign_in_provider !== "phone") throw new Error("Firebase phone identity is missing or invalid.");
  return { uid, phone };
}

async function otpExchange(body: Record<string, unknown>, request: Request) {
  if (typeof body.idToken !== "string" || body.idToken.length < 20) {
    return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "A Firebase ID token is required." } }, 400);
  }
  const requestedRole = body.role === undefined ? "CUSTOMER" : parseRole(body.role);
  if (!requestedRole) {
    return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "Valid account role is required." } }, 400);
  }
  const account = typeof body.phone === "string" ? body.phone : "otp-unknown";
  if (!(await authRateLimit(account, request))) {
    return json({ ok: false, error: { code: "RATE_LIMITED", message: "Too many OTP requests. Please try again shortly." } }, 429);
  }
  let verified: { uid: string; phone: string };
  try {
    verified = await verifyFirebaseIdToken(body.idToken);
  } catch {
    return json({ ok: false, error: { code: "UNAUTHORIZED", message: "Invalid or expired Firebase OTP token." } }, 401);
  }

  const byUid = await client().from("User").select(USER_SELECT).eq("firebaseUid", verified.uid).maybeSingle();
  if (byUid.error) throw byUid.error;
  const byPhone = byUid.data ? null : await client().from("User").select(USER_SELECT).eq("phone", verified.phone).maybeSingle();
  if (byPhone?.error) throw byPhone.error;
  let user = (byUid.data ?? byPhone?.data ?? null) as User | null;

  if (user && user.firebaseUid && user.firebaseUid !== verified.uid) {
    return json({ ok: false, error: { code: "CONFLICT", message: "Phone number is already linked to a different Firebase identity." } }, 409);
  }
  if (user && (user.isDeleted || user.isSuspended)) {
    return json({ ok: false, error: { code: "FORBIDDEN", message: "This account is inactive or suspended." } }, 403);
  }
  if (user && user.role === "ADMIN") {
    return json({ ok: false, error: { code: "FORBIDDEN", message: "Admin accounts cannot sign in via mobile OTP." } }, 403);
  }
  if (user && user.role !== requestedRole) {
    return roleMismatchResponse(user.role);
  }
  if (user && user.role === "AGENT" && extractAgentStatus(user) !== "APPROVED") {
    return json({ ok: false, error: { code: "FORBIDDEN", message: "Professional account is not approved." } }, 403);
  }

  const termsAccepted = parseBool(body.termsAccepted);
  const termsVersion =
    typeof body.termsVersion === "string" && body.termsVersion.trim()
      ? body.termsVersion.trim().slice(0, 32)
      : DEFAULT_TERMS_VERSION;
  const marketingConsent = parseBool(body.marketingConsent);

  if (!user) {
    if (requestedRole === "AGENT") {
      return json({ ok: false, error: { code: "FORBIDDEN", message: "Professional accounts must be approved before OTP sign-in." } }, 403);
    }
    if (!termsAccepted) {
      return json({
        ok: true,
        data: {
          requiresTermsConsent: true,
          phone: verified.phone,
          message: "Please accept the Terms & Conditions and Privacy Policy to finish creating your customer account.",
        },
      });
    }
    const userId = generateId();
    const now = new Date().toISOString();
    const optionalName = typeof body.name === "string" && body.name.trim() ? body.name.trim().slice(0, 100) : null;
    const created = await client()
      .from("User")
      .insert({
        id: userId,
        phone: verified.phone,
        firebaseUid: verified.uid,
        name: optionalName,
        role: "CUSTOMER",
        isSuspended: false,
        isDeleted: false,
        updatedAt: now,
      })
      .select(USER_SELECT)
      .single();
    if (created.error) throw created.error;
    user = created.data as unknown as User;
    await ensureCustomerProfile(user.id, optionalName ?? verified.phone, verified.phone);
    await recordTermsConsent(user.id, termsVersion, marketingConsent, "MOBILE_PHONE_OTP_SIGNUP");
    return json({ ok: true, data: await issuePair(user) }, 201);
  }

  if (!user.firebaseUid) {
    const linked = await client()
      .from("User")
      .update({ firebaseUid: verified.uid, updatedAt: new Date().toISOString() })
      .eq("id", user.id)
      .is("firebaseUid", null)
      .select(USER_SELECT)
      .single();
    if (linked.error || !linked.data) {
      return json({ ok: false, error: { code: "CONFLICT", message: "Account linking could not be completed safely." } }, 409);
    }
    user = linked.data as unknown as User;
  }

  if (user.role === "CUSTOMER") {
    await ensureCustomerProfile(user.id, user.name ?? verified.phone, user.phone ?? verified.phone);
  }
  if (termsAccepted) {
    await recordTermsConsent(user.id, termsVersion, marketingConsent, "MOBILE_PHONE_OTP_LOGIN");
  }
  return json({ ok: true, data: await issuePair(user) });
}

function normalizeAgentWorkType(raw: unknown): "SERVICE_TO_SERVICE" | "HOURLY" | "WEEKLY" | "MONTHLY" | null {
  if (typeof raw !== "string") return null;
  const upper = raw.trim().toUpperCase().replace(/[\s-]+/g, "_");
  if (upper === "SERVICE_TO_SERVICE" || upper === "HOURLY" || upper === "WEEKLY" || upper === "MONTHLY") {
    return upper;
  }
  return null;
}

function workTypeLabel(code: string | null | undefined): string {
  switch (normalizeAgentWorkType(code)) {
    case "HOURLY":
      return "Hourly Based";
    case "WEEKLY":
      return "Weekly Based";
    case "MONTHLY":
      return "Monthly Based";
    case "SERVICE_TO_SERVICE":
    default:
      return "Service-to-Service";
  }
}

function buildOnboardingSummary(params: {
  userId: string;
  agentId: string;
  mobileVerified: boolean;
  fullName?: string | null;
  profilePhotoPath?: string | null;
  bio?: string | null;
  experienceYears?: number | null;
  experienceLabel?: string | null;
  languages?: string[] | null;
  legalAccepted: boolean;
  acceptedTermsVersion?: string | null;
  acceptedPrivacyVersion?: string | null;
  acceptedAt?: string | null;
  activeServicesCount: number;
  coverageRadius?: number | null;
  hourlyRateInr?: number | null;
  servicesConfiguredAt?: string | null;
  verificationStatus: string;
  workType?: string | null;
}) {
  const missing: string[] = [];
  if (!params.fullName?.trim()) missing.push("fullName");
  if (!params.profilePhotoPath?.trim()) missing.push("profilePhoto");
  if (!params.bio?.trim()) missing.push("bio");
  const hasExp = (typeof params.experienceYears === "number" && params.experienceYears >= 0) || Boolean(params.experienceLabel?.trim());
  if (!hasExp) missing.push("experience");
  if (!Array.isArray(params.languages) || params.languages.filter((l) => l.trim()).length === 0) missing.push("languages");
  const completedCount = 5 - missing.length;
  const percent = Math.round((completedCount / 5) * 100);
  const profileCompleted = missing.length === 0;
  const servicesConfigured =
    params.activeServicesCount > 0 &&
    typeof params.coverageRadius === "number" &&
    params.coverageRadius >= 1 &&
    (Boolean(params.servicesConfiguredAt) || (typeof params.hourlyRateInr === "number" && params.hourlyRateInr > 0));
  const norm = params.verificationStatus === "APPROVED" || params.verificationStatus === "REJECTED" || params.verificationStatus === "SUSPENDED" ? params.verificationStatus : "PENDING";
  let currentStage = "IDENTITY_VERIFICATION_PENDING";
  if (!params.mobileVerified) currentStage = "MOBILE_OTP";
  else if (!params.legalAccepted) currentStage = "LEGAL_ACCEPTANCE";
  else if (!profileCompleted) currentStage = "PROFILE_COMPLETION";
  else if (!servicesConfigured) currentStage = "SERVICE_CONFIGURATION";
  else if (norm === "REJECTED" || norm === "SUSPENDED") currentStage = "REJECTED";
  else if (norm === "APPROVED") currentStage = "DASHBOARD";
  return {
    userId: params.userId,
    agentId: params.agentId,
    role: "AGENT",
    mobileVerified: params.mobileVerified,
    emailVerified: false,
    legalAccepted: params.legalAccepted,
    acceptedTermsVersion: params.acceptedTermsVersion ?? null,
    acceptedPrivacyVersion: params.acceptedPrivacyVersion ?? null,
    acceptedAt: params.acceptedAt ?? null,
    requiredTermsVersion: CURRENT_LEGAL_VERSION,
    requiredPrivacyVersion: CURRENT_LEGAL_VERSION,
    profileCompleted,
    profileCompletion: {
      percent,
      status: profileCompleted ? "COMPLETE" : completedCount <= 2 ? "NEEDS_ATTENTION" : "INCOMPLETE",
      missingFields: missing,
      completedCount,
      totalRequired: 5,
    },
    servicesConfigured,
    activeServicesCount: params.activeServicesCount,
    verificationStatus: norm,
    workType: normalizeAgentWorkType(params.workType) ?? "SERVICE_TO_SERVICE",
    workTypeLabel: workTypeLabel(params.workType),
    currentStage,
    canAccessDashboard: params.mobileVerified && params.legalAccepted && profileCompleted && servicesConfigured && norm === "APPROVED",
  };
}

function buildAgentVerificationState(agentId: string, hasVerifiedFirebasePhone: boolean, verificationStatus: string, onboardingComplete = false) {
  const norm = verificationStatus === "APPROVED" || verificationStatus === "REJECTED" || verificationStatus === "SUSPENDED" ? verificationStatus : "PENDING";
  if (!hasVerifiedFirebasePhone) {
    return {
      agentId,
      mobileVerified: false,
      emailVerified: false,
      registrationStatus: "contact_verification_pending",
      verificationStatus: norm,
      nextAllowedAction: "VERIFY_MOBILE",
    };
  }
  if (!onboardingComplete) {
    return {
      agentId,
      mobileVerified: true,
      emailVerified: false,
      registrationStatus: "onboarding_pending",
      verificationStatus: norm,
      nextAllowedAction: "CONTINUE_ONBOARDING",
    };
  }
  if (norm === "APPROVED") {
    return {
      agentId,
      mobileVerified: true,
      emailVerified: false,
      registrationStatus: "approved",
      verificationStatus: "APPROVED",
      nextAllowedAction: "ENTER_DASHBOARD",
    };
  }
  if (norm === "REJECTED" || norm === "SUSPENDED") {
    return {
      agentId,
      mobileVerified: true,
      emailVerified: false,
      registrationStatus: "rejected",
      verificationStatus: norm,
      nextAllowedAction: "CONTACT_SUPPORT",
    };
  }
  return {
    agentId,
    mobileVerified: true,
    emailVerified: false,
    registrationStatus: "identity_verification_pending",
    verificationStatus: "PENDING",
    nextAllowedAction: "AWAIT_ADMIN_VERIFICATION",
  };
}

async function agentMobileCheckRegistered(body: Record<string, unknown>, request: Request) {
  const phone = typeof body.phone === "string" ? body.phone.trim() : "";
  if (!/^\+[1-9]\d{6,14}$/.test(phone)) {
    return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "Enter a valid mobile number with country code." } }, 400);
  }
  if (!(await authRateLimit(`check:${phone}`, request))) {
    return json({ ok: false, error: { code: "RATE_LIMITED", message: "Too many login attempts. Please try again shortly." } }, 429);
  }
  const fields = "id,role,isSuspended,isDeleted,firebaseUid,passwordHash,AgentProfile(id,verificationStatus)";
  const { data, error } = await client().from("User").select(fields).eq("phone", phone).maybeSingle();
  if (error) throw error;
  const user = data as (Omit<User, "AgentProfile"> & { AgentProfile?: { id: string; verificationStatus: string } | { id: string; verificationStatus: string }[] | null }) | null;
  if (!user) {
    return json({ ok: false, error: { code: "NOT_FOUND", message: "No Agent account is registered for this mobile number. Please register as an Agent first." } }, 404);
  }
  if (user.role === "ADMIN" || user.isDeleted || user.isSuspended) {
    return json({ ok: false, error: { code: "FORBIDDEN", message: "This account is inactive or cannot sign in as an Agent." } }, 403);
  }
  const profile = Array.isArray(user.AgentProfile) ? user.AgentProfile[0] ?? null : user.AgentProfile ?? null;
  if (user.role !== "AGENT" || !profile) {
    return json({ ok: false, error: { code: "FORBIDDEN", message: "This mobile number is not registered as a BookAmigo Agent. Please complete Agent registration first." } }, 403);
  }
  return json({
    ok: true,
    data: {
      registered: true,
      verificationStatus: profile.verificationStatus,
      agentId: profile.id,
      hasPassword: Boolean(user.passwordHash),
      mobileVerified: Boolean(user.firebaseUid && phone),
    },
  });
}

async function agentLoginSessionPayload(user: User, agentProfile: { id: string; status: string; verificationStatus: string; workType?: string | null; name?: string | null; bio?: string | null; experienceYears?: number | null; experienceLabel?: string | null; languages?: string[] | null; profilePhotoPath?: string | null; hourlyRateInr?: number | null; servicesConfiguredAt?: string | null; coverageRadius?: number | null }) {
  const [legalRes, svcCountRes] = await Promise.all([
    client().from("AgentLegalAcceptance").select("termsVersion,privacyVersion,acceptedAt").eq("userId", user.id).eq("termsVersion", CURRENT_LEGAL_VERSION).eq("privacyVersion", CURRENT_LEGAL_VERSION).maybeSingle(),
    client().from("AgentService").select("id", { count: "exact", head: true }).eq("agentId", agentProfile.id),
  ]);
  const legalRow = legalRes.data as { termsVersion?: string; privacyVersion?: string; acceptedAt?: string } | null;
  const onboarding = buildOnboardingSummary({
    userId: user.id,
    agentId: agentProfile.id,
    mobileVerified: Boolean(user.firebaseUid && user.phone),
    fullName: agentProfile.name ?? user.name,
    profilePhotoPath: agentProfile.profilePhotoPath,
    bio: agentProfile.bio,
    experienceYears: agentProfile.experienceYears,
    experienceLabel: agentProfile.experienceLabel,
    languages: agentProfile.languages,
    legalAccepted: Boolean(legalRow),
    acceptedTermsVersion: legalRow?.termsVersion ?? null,
    acceptedPrivacyVersion: legalRow?.privacyVersion ?? null,
    acceptedAt: legalRow?.acceptedAt ?? null,
    activeServicesCount: svcCountRes.count ?? 0,
    coverageRadius: agentProfile.coverageRadius,
    hourlyRateInr: agentProfile.hourlyRateInr,
    servicesConfiguredAt: agentProfile.servicesConfiguredAt,
    verificationStatus: agentProfile.verificationStatus,
    workType: agentProfile.workType,
  });
  const state = buildAgentVerificationState(agentProfile.id, Boolean(user.firebaseUid && user.phone), agentProfile.verificationStatus, onboarding.legalAccepted && onboarding.profileCompleted && onboarding.servicesConfigured);
  const sessionPair = agentProfile.status !== "SUSPENDED" ? await issuePair({ ...user, AgentProfile: { status: agentProfile.status } }) : null;
  return {
    ...state,
    onboarding,
    token: sessionPair?.token ?? null,
    refreshToken: sessionPair?.refreshToken ?? null,
    user: { id: user.id, email: user.email, phone: user.phone, name: user.name, role: user.role, agentStatus: agentProfile.verificationStatus },
  };
}

async function agentPasswordLogin(body: Record<string, unknown>, request: Request) {
  const rawIdentifier =
    typeof body.phone === "string" && body.phone.trim()
      ? body.phone.trim()
      : typeof body.email === "string" && body.email.trim()
      ? body.email.trim()
      : typeof body.identifier === "string" && body.identifier.trim()
      ? body.identifier.trim()
      : "";
  const password = typeof body.password === "string" ? body.password : "";
  if (!rawIdentifier || !password) {
    return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "Email or mobile number and password are required." } }, 400);
  }
  const isEmail = rawIdentifier.includes("@");
  const normalizedEmail = isEmail ? rawIdentifier.toLowerCase() : null;
  const phoneLookup = isEmail ? null : normalizePhoneIdentifier(rawIdentifier);
  if (!isEmail && !phoneLookup) {
    return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "Please enter a valid email address or 10-digit mobile number." } }, 400);
  }
  const rateKey = normalizedEmail ?? phoneLookup!.normalized;
  if (!(await authRateLimit(`agent-pw:${rateKey}`, request))) {
    return json({ ok: false, error: { code: "RATE_LIMITED", message: "Too many sign-in attempts. Please try again shortly." } }, 429);
  }
  const fields = "id,email,phone,firebaseUid,passwordHash,name,role,isSuspended,isDeleted,AgentProfile(id,status,verificationStatus,workType,name,bio,experienceYears,experienceLabel,languages,profilePhotoPath,hourlyRateInr,servicesConfiguredAt,coverageRadius)";
  const { data, error } = isEmail
    ? await client().from("User").select(fields).eq("email", normalizedEmail).maybeSingle()
    : await client().from("User").select(fields).in("phone", phoneLookup!.candidates).limit(1).maybeSingle();
  if (error) throw error;
  type AgentRow = { id: string; status: string; verificationStatus: string; workType?: string | null; name?: string | null; bio?: string | null; experienceYears?: number | null; experienceLabel?: string | null; languages?: string[] | null; profilePhotoPath?: string | null; hourlyRateInr?: number | null; servicesConfiguredAt?: string | null; coverageRadius?: number | null };
  const user = data as (Omit<User, "AgentProfile"> & { AgentProfile?: AgentRow | AgentRow[] | null }) | null;
  if (!user || user.isDeleted || user.isSuspended || user.role !== "AGENT") {
    return json({ ok: false, error: { code: "UNAUTHORIZED", message: "Invalid email/mobile number or password." } }, 401);
  }
  const agentProfile = Array.isArray(user.AgentProfile) ? user.AgentProfile[0] ?? null : user.AgentProfile ?? null;
  if (!agentProfile) {
    return json({ ok: false, error: { code: "FORBIDDEN", message: "Agent profile is missing for this account." } }, 403);
  }
  if (!user.firebaseUid || !user.phone) {
    return json({ ok: false, error: { code: "MOBILE_OTP_REQUIRED", message: "Please complete first-time mobile OTP verification before signing in with your password." } }, 403);
  }
  if (!user.passwordHash) {
    return json({ ok: false, error: { code: "PASSWORD_NOT_SET", message: "No password is set for this account yet. Use Forgot Password to set one via mobile OTP." } }, 403);
  }
  const valid = await bcrypt.compare(password, user.passwordHash);
  if (!valid) {
    return json({ ok: false, error: { code: "UNAUTHORIZED", message: "Invalid mobile number or password." } }, 401);
  }
  const nowIso = new Date().toISOString();
  await client()
    .from("AgentProfile")
    .update({ isOnline: false, availabilityUpdatedAt: nowIso, updatedAt: nowIso })
    .eq("id", agentProfile.id);
  await client().from("AuditLog").insert({ id: crypto.randomUUID(), actorId: user.id, action: "AGENT_PASSWORD_LOGIN", entity: "AgentProfile", targetType: "AgentProfile", targetId: agentProfile.id });
  return json({ ok: true, data: await agentLoginSessionPayload(user as unknown as User, agentProfile) });
}

async function agentForgotPasswordReset(body: Record<string, unknown>, request: Request) {
  if (typeof body.idToken !== "string" || body.idToken.length < 20) {
    return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "A verified Firebase OTP token is required." } }, 400);
  }
  const expectedPhone = typeof body.expectedPhone === "string" && body.expectedPhone.trim() ? body.expectedPhone.trim() : null;
  const passwordErr = validateStrongPasswordPolicy(body.newPassword);
  if (passwordErr) {
    return json({ ok: false, error: { code: "VALIDATION_ERROR", message: passwordErr } }, 400);
  }
  if (!(await authRateLimit(expectedPhone ? `reset:${expectedPhone}` : "agent-reset", request))) {
    return json({ ok: false, error: { code: "RATE_LIMITED", message: "Too many reset attempts. Please try again shortly." } }, 429);
  }
  let verified: { uid: string; phone: string };
  try { verified = await verifyFirebaseIdToken(body.idToken); } catch {
    return json({ ok: false, error: { code: "UNAUTHORIZED", message: "Invalid or expired Firebase OTP token." } }, 401);
  }
  if (expectedPhone && expectedPhone !== verified.phone) {
    return json({ ok: false, error: { code: "PHONE_MISMATCH", message: "Verified mobile number does not match the requested account." } }, 409);
  }
  const fields = "id,email,phone,firebaseUid,passwordHash,name,role,isSuspended,isDeleted,AgentProfile(id,status,verificationStatus,workType,name,bio,experienceYears,experienceLabel,languages,profilePhotoPath,hourlyRateInr,servicesConfiguredAt,coverageRadius)";
  const { data, error } = await client().from("User").select(fields).eq("phone", verified.phone).maybeSingle();
  if (error) throw error;
  type AgentRow = { id: string; status: string; verificationStatus: string; workType?: string | null; name?: string | null; bio?: string | null; experienceYears?: number | null; experienceLabel?: string | null; languages?: string[] | null; profilePhotoPath?: string | null; hourlyRateInr?: number | null; servicesConfiguredAt?: string | null; coverageRadius?: number | null };
  const user = data as (Omit<User, "AgentProfile"> & { AgentProfile?: AgentRow | AgentRow[] | null }) | null;
  if (!user || user.role !== "AGENT") {
    return json({ ok: false, error: { code: "NOT_FOUND", message: "No Agent account is registered for this mobile number." } }, 404);
  }
  if (user.isDeleted || user.isSuspended) {
    return json({ ok: false, error: { code: "FORBIDDEN", message: "This account is inactive or suspended." } }, 403);
  }
  if (user.firebaseUid && user.firebaseUid !== verified.uid) {
    return json({ ok: false, error: { code: "CONFLICT", message: "This mobile number is linked to a different verified Firebase identity." } }, 409);
  }
  const agentProfile = Array.isArray(user.AgentProfile) ? user.AgentProfile[0] ?? null : user.AgentProfile ?? null;
  if (!agentProfile) {
    return json({ ok: false, error: { code: "FORBIDDEN", message: "Agent profile is missing for this account." } }, 403);
  }
  const newHash = await bcrypt.hash(body.newPassword as string, 10);
  const nowIso = new Date().toISOString();
  const updated = await client().from("User").update({
    passwordHash: newHash,
    firebaseUid: user.firebaseUid ?? verified.uid,
    updatedAt: nowIso,
  }).eq("id", user.id).select("id,email,phone,firebaseUid,passwordHash,name,role,isSuspended,isDeleted").single();
  if (updated.error) throw updated.error;
  await client().from("AuditLog").insert({ id: crypto.randomUUID(), actorId: user.id, action: "AGENT_PASSWORD_RESET", entity: "User", targetType: "User", targetId: user.id });
  return json({ ok: true, data: await agentLoginSessionPayload(updated.data as unknown as User, agentProfile) });
}

async function agentMobileVerifyFirebase(body: Record<string, unknown>, request: Request) {
  if (typeof body.idToken !== "string" || body.idToken.length < 20) {
    return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "A Firebase ID token is required." } }, 400);
  }
  const expectedPhone = typeof body.expectedPhone === "string" && body.expectedPhone.trim() ? body.expectedPhone.trim() : null;
  if (!(await authRateLimit(expectedPhone ?? "agent-otp", request))) {
    return json({ ok: false, error: { code: "RATE_LIMITED", message: "Too many OTP requests. Please try again shortly." } }, 429);
  }
  let verified: { uid: string; phone: string };
  try {
    verified = await verifyFirebaseIdToken(body.idToken);
  } catch {
    return json({ ok: false, error: { code: "UNAUTHORIZED", message: "Invalid or expired Firebase OTP token." } }, 401);
  }
  if (expectedPhone && expectedPhone !== verified.phone) {
    return json({ ok: false, error: { code: "PHONE_MISMATCH", message: "The verified mobile number does not match the number entered on your registration." } }, 409);
  }
  const reg = body.registration && typeof body.registration === "object" ? (body.registration as Record<string, unknown>) : null;
  const regName = typeof reg?.fullName === "string" ? reg.fullName.trim() : "";
  const regEmail = typeof reg?.email === "string" ? reg.email.trim().toLowerCase() : "";
  const regPassword = typeof reg?.password === "string" ? reg.password : "";
  const regBioAudioLang = typeof reg?.bioAudioLanguage === "string" && reg.bioAudioLanguage.trim() ? reg.bioAudioLanguage.trim().slice(0, 32) : null;
  if (reg && (!regName || reg.termsAccepted !== true || reg.privacyAccepted !== true)) {
    return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "Complete registration details and policy acceptance are required." } }, 400);
  }
  if (regEmail && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(regEmail)) {
    return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "Please enter a valid email address or leave email blank." } }, 400);
  }
  // Optional/required accounting & payout details captured during Agent registration (strictly masked!).
  let regPayoutFields: { payoutAccount: string; payoutAccountType: string; payoutAccountMask: string; payoutVerificationStatus: string } | null = null;
  if (reg && typeof reg.payoutType === "string" && reg.payoutType.trim()) {
    const pType = reg.payoutType.trim().toUpperCase();
    if (pType === "UPI") {
      const upiId = typeof reg.upiId === "string" ? reg.upiId.trim().toLowerCase() : "";
      if (!/^[\w.-]{2,64}@[\w.-]{2,64}$/.test(upiId)) {
        return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "Please enter a valid UPI ID (e.g., name@upi)." } }, 400);
      }
      const [localPart, domainPart] = upiId.split("@");
      const maskedLocal = localPart.length <= 2 ? `${localPart[0] ?? "*"}*` : `${localPart.slice(0, 2)}***${localPart.slice(-1)}`;
      regPayoutFields = {
        payoutAccount: `UPI:${upiId}`,
        payoutAccountType: "UPI",
        payoutAccountMask: `${maskedLocal}@${domainPart}`,
        payoutVerificationStatus: "PENDING_ADMIN_REVIEW",
      };
    } else if (pType === "BANK") {
      const bankName = typeof reg.bankName === "string" ? reg.bankName.trim().slice(0, 80) : "";
      const ifsc = typeof reg.ifsc === "string" ? reg.ifsc.trim().toUpperCase() : "";
      const accountNumber = typeof reg.accountNumber === "string" ? reg.accountNumber.replace(/\s+/g, "") : "";
      if (!bankName || !/^[A-Z]{4}0[A-Z0-9]{6}$/.test(ifsc) || !/^\d{9,18}$/.test(accountNumber)) {
        return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "Please enter a valid bank name, 11-character IFSC code, and 9–18 digit account number." } }, 400);
      }
      const last4 = accountNumber.slice(-4);
      // Never persist plaintext full bank account numbers; keep only masked representation.
      regPayoutFields = {
        payoutAccount: `BANK:${bankName}:${ifsc}:****${last4}`,
        payoutAccountType: "BANK",
        payoutAccountMask: `${bankName} • ****${last4}`,
        payoutVerificationStatus: "PENDING_ADMIN_REVIEW",
      };
    } else {
      return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "Payout method must be UPI or BANK." } }, 400);
    }
  }
  const regWorkType = reg ? normalizeAgentWorkType(reg.workType) : null;
  if (reg && reg.workType !== undefined && reg.workType !== null && !regWorkType) {
    return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "Please select a valid BookAmigo work type." } }, 400);
  }
  if (reg && regPassword) {
    const pwErr = validateStrongPasswordPolicy(regPassword);
    if (pwErr) return json({ ok: false, error: { code: "VALIDATION_ERROR", message: pwErr } }, 400);
  }
  const regPasswordHash = regPassword ? await bcrypt.hash(regPassword, 10) : null;
  const fields = "id,email,phone,firebaseUid,passwordHash,name,role,isSuspended,isDeleted,AgentProfile(id,status,verificationStatus,workType,name,bio,experienceYears,experienceLabel,languages,profilePhotoPath,hourlyRateInr,servicesConfiguredAt,coverageRadius)";
  const byUid = await client().from("User").select(fields).eq("firebaseUid", verified.uid).maybeSingle();
  if (byUid.error) throw byUid.error;
  const byPhone = byUid.data ? null : await client().from("User").select(fields).eq("phone", verified.phone).maybeSingle();
  if (byPhone?.error) throw byPhone.error;
  const byEmail = !byUid.data && !byPhone?.data && regEmail ? await client().from("User").select(fields).eq("email", regEmail).maybeSingle() : null;
  if (byEmail?.error) throw byEmail.error;
  type AgentProfileRow = {
    id: string;
    status: string;
    verificationStatus: string;
    workType?: string | null;
    name?: string | null;
    bio?: string | null;
    experienceYears?: number | null;
    experienceLabel?: string | null;
    languages?: string[] | null;
    profilePhotoPath?: string | null;
    hourlyRateInr?: number | null;
    coverageRadius?: number | null;
  };
  type AgentLookupUser = Omit<User, "AgentProfile"> & { AgentProfile?: AgentProfileRow | AgentProfileRow[] | null };
  let user = (byUid.data ?? byPhone?.data ?? byEmail?.data ?? null) as AgentLookupUser | null;

  if (user) {
    if (user.role === "ADMIN") return json({ ok: false, error: { code: "FORBIDDEN", message: "Admin accounts cannot verify via Agent mobile OTP." } }, 403);
    if (user.isDeleted || user.isSuspended) return json({ ok: false, error: { code: "FORBIDDEN", message: "This account is inactive or suspended." } }, 403);
    if (user.firebaseUid && user.firebaseUid !== verified.uid) {
      const matchedByEmailOnly = !byUid.data && !byPhone?.data && Boolean(byEmail?.data);
      return json(
        {
          ok: false,
          error: {
            code: "CONFLICT",
            message: matchedByEmailOnly
              ? "This email address is already registered with a different verified mobile number. Use a new email address or sign in with your existing account."
              : "This mobile number is already linked to a different verified account.",
          },
        },
        409,
      );
    }
    if (regEmail) {
      const emailCheck = await client().from("User").select("id").eq("email", regEmail).maybeSingle();
      if (emailCheck.error) throw emailCheck.error;
      if (emailCheck.data && emailCheck.data.id !== user.id) {
        return json({ ok: false, error: { code: "CONFLICT", message: "An account with this email address already exists under a different mobile number." } }, 409);
      }
    }
  }
  if (!user && !reg) {
    return json({ ok: false, error: { code: "NOT_FOUND", message: "No Agent account found for this mobile number. Please register as an Agent first." } }, 404);
  }
  const nowIso = new Date().toISOString();
  const regLanguages = Array.isArray(reg?.languages) ? reg.languages.filter((x): x is string => typeof x === "string" && x.trim().length > 0).map((x) => x.trim()) : null;
  const regExpLabel = typeof reg?.experienceLabel === "string" && reg.experienceLabel.trim() ? reg.experienceLabel.trim() : null;
  const regRateInr = typeof reg?.hourlyRateInr === "number" && Number.isFinite(reg.hourlyRateInr) && reg.hourlyRateInr > 0 ? Math.trunc(reg.hourlyRateInr) : null;
  const regSlugs = Array.isArray(reg?.categorySlugs) ? reg.categorySlugs.filter((x): x is string => typeof x === "string" && x.trim().length > 0).map((x) => x.trim().toLowerCase()) : [];
  const profileSelect = "id,status,verificationStatus,workType,name,bio,experienceYears,experienceLabel,languages,profilePhotoPath,hourlyRateInr,servicesConfiguredAt,coverageRadius";
  let agentProfile: AgentProfileRow | null = null;
  if (!user && reg) {
    if (!regWorkType) {
      return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "Please select how you would like to work with BookAmigo." } }, 400);
    }
    const newUserId = crypto.randomUUID();
    const createdUser = await client()
      .from("User")
      .insert({ id: newUserId, phone: verified.phone, firebaseUid: verified.uid, email: regEmail || null, name: regName, role: "AGENT", ...(regPasswordHash ? { passwordHash: regPasswordHash } : {}), updatedAt: nowIso })
      .select("id,email,phone,firebaseUid,passwordHash,name,role,isSuspended,isDeleted")
      .single();
    if (createdUser.error) throw createdUser.error;
    const expYears = typeof reg.experienceYearsApprox === "number" ? Math.max(0, Math.min(60, Math.trunc(reg.experienceYearsApprox))) : 0;
    const radius = typeof reg.serviceRadiusKm === "number" ? Math.max(1, Math.min(200, Math.trunc(reg.serviceRadiusKm))) : 10;
    const bio = typeof reg.bio === "string" && reg.bio.trim() ? reg.bio.trim().slice(0, 500) : null;
    const createdProfile = await client()
      .from("AgentProfile")
      .insert({
        id: crypto.randomUUID(),
        userId: newUserId,
        name: regName,
        bio,
        ...(regBioAudioLang ? { bioAudioLanguage: regBioAudioLang } : {}),
        experienceYears: expYears,
        experienceLabel: regExpLabel,
        languages: regLanguages ?? [],
        hourlyRateInr: regRateInr,
        coverageRadius: radius,
        workType: regWorkType,
        workTypeUpdatedAt: nowIso,
        ...(regPayoutFields ?? {}),
        status: "PENDING",
        verificationStatus: "PENDING",
        updatedAt: nowIso,
      })
      .select(profileSelect)
      .single();
    if (createdProfile.error) throw createdProfile.error;
    user = createdUser.data as unknown as AgentLookupUser;
    agentProfile = createdProfile.data as unknown as AgentProfileRow;
  } else if (user) {
    if (user.role !== "AGENT" && !reg) {
      return json({ ok: false, error: { code: "FORBIDDEN", message: "This mobile number is registered as a Customer account, not an Agent account." } }, 403);
    }
    const updateUserPayload: Record<string, unknown> = { firebaseUid: verified.uid, phone: verified.phone, updatedAt: nowIso };
    if (reg) {
      updateUserPayload.name = regName;
      if (regEmail) updateUserPayload.email = regEmail;
      updateUserPayload.role = "AGENT";
      if (regPasswordHash) updateUserPayload.passwordHash = regPasswordHash;
    }
    const updatedUser = await client()
      .from("User")
      .update(updateUserPayload)
      .eq("id", user.id)
      .select("id,email,phone,firebaseUid,passwordHash,name,role,isSuspended,isDeleted")
      .single();
    if (updatedUser.error) throw updatedUser.error;
    const existingProfile = Array.isArray(user.AgentProfile) ? user.AgentProfile[0] ?? null : user.AgentProfile ?? null;
    if (!existingProfile && reg) {
      if (!regWorkType) {
        return json({ ok: false, error: { code: "VALIDATION_ERROR", message: "Please select how you would like to work with BookAmigo." } }, 400);
      }
      const expYears = typeof reg.experienceYearsApprox === "number" ? Math.max(0, Math.min(60, Math.trunc(reg.experienceYearsApprox))) : 0;
      const radius = typeof reg.serviceRadiusKm === "number" ? Math.max(1, Math.min(200, Math.trunc(reg.serviceRadiusKm))) : 10;
      const bio = typeof reg.bio === "string" && reg.bio.trim() ? reg.bio.trim().slice(0, 500) : null;
      const createdProfile = await client()
        .from("AgentProfile")
        .insert({
          id: crypto.randomUUID(),
          userId: user.id,
          name: regName,
          bio,
          ...(regBioAudioLang ? { bioAudioLanguage: regBioAudioLang } : {}),
          experienceYears: expYears,
          experienceLabel: regExpLabel,
          languages: regLanguages ?? [],
          hourlyRateInr: regRateInr,
          coverageRadius: radius,
          workType: regWorkType,
          workTypeUpdatedAt: nowIso,
          ...(regPayoutFields ?? {}),
          status: "PENDING",
          verificationStatus: "PENDING",
          updatedAt: nowIso,
        })
        .select(profileSelect)
        .single();
      if (createdProfile.error) throw createdProfile.error;
      agentProfile = createdProfile.data as unknown as AgentProfileRow;
    } else if (existingProfile && reg) {
      const expYears = typeof reg.experienceYearsApprox === "number" ? Math.max(0, Math.min(60, Math.trunc(reg.experienceYearsApprox))) : existingProfile.experienceYears ?? 0;
      const radius = typeof reg.serviceRadiusKm === "number" ? Math.max(1, Math.min(200, Math.trunc(reg.serviceRadiusKm))) : existingProfile.coverageRadius ?? 10;
      const bio = typeof reg.bio === "string" && reg.bio.trim() ? reg.bio.trim().slice(0, 500) : existingProfile.bio ?? null;
      const updatedProfile = await client()
        .from("AgentProfile")
        .update({
          name: regName,
          bio,
          ...(regBioAudioLang ? { bioAudioLanguage: regBioAudioLang } : {}),
          experienceYears: expYears,
          ...(regExpLabel ? { experienceLabel: regExpLabel } : {}),
          ...(regLanguages && regLanguages.length > 0 ? { languages: regLanguages } : {}),
          ...(regRateInr ? { hourlyRateInr: regRateInr } : {}),
          ...(regWorkType ? { workType: regWorkType, workTypeUpdatedAt: nowIso } : {}),
          coverageRadius: radius,
          updatedAt: nowIso,
        })
        .eq("id", existingProfile.id)
        .select(profileSelect)
        .single();
      if (updatedProfile.error) throw updatedProfile.error;
      agentProfile = updatedProfile.data as unknown as AgentProfileRow;
    } else {
      agentProfile = existingProfile;
    }
    user = updatedUser.data as unknown as AgentLookupUser;
  }
  if (!agentProfile || !user) {
    return json({ ok: false, error: { code: "FORBIDDEN", message: "Agent profile is missing for this account." } }, 403);
  }
  if (reg && regSlugs.length > 0) {
    const catsRes = await client().from("ServiceCategory").select("id,slug").in("slug", regSlugs).eq("isActive", true);
    const catIds = ((catsRes.data ?? []) as Array<{ id: string }>).map((c) => c.id);
    if (catIds.length > 0) {
      const svcsRes = await client().from("Service").select("id,categoryId,basePrice").in("categoryId", catIds).eq("isActive", true);
      const pickedPerCat = new Map<string, { id: string; categoryId: string; basePrice: number }>();
      for (const s of (svcsRes.data ?? []) as Array<{ id: string; categoryId: string; basePrice: number }>) {
        if (!pickedPerCat.has(s.categoryId)) pickedPerCat.set(s.categoryId, s);
      }
      for (const svc of pickedPerCat.values()) {
        const pricePaise = regRateInr ? regRateInr * 100 : svc.basePrice;
        await client().from("AgentService").upsert({
          id: crypto.randomUUID(),
          agentId: agentProfile.id,
          serviceId: svc.id,
          price: pricePaise,
          isActive: false,
        }, { onConflict: "agentId,serviceId" });
      }
    }
  }
  if (regWorkType) {
    const wtHistCheck = await client().from("WorkTypeHistory").select("id", { count: "exact", head: true }).eq("agentId", agentProfile.id);
    if ((wtHistCheck.count ?? 0) === 0) {
      await client().from("WorkTypeHistory").insert({
        id: crypto.randomUUID(),
        agentId: agentProfile.id,
        previousWorkType: null,
        newWorkType: regWorkType,
        source: "REGISTRATION",
        actorUserId: user.id,
        note: "Selected during Agent registration",
      });
    }
  }
  await client().from("AuditLog").insert({
    id: crypto.randomUUID(),
    actorId: user.id,
    action: "AGENT_MOBILE_OTP_VERIFIED",
    entity: "AgentProfile",
    targetType: "AgentProfile",
    targetId: agentProfile.id,
  });
  const [legalRes, svcCountRes] = await Promise.all([
    client().from("AgentLegalAcceptance").select("termsVersion,privacyVersion,acceptedAt").eq("userId", user.id).eq("termsVersion", CURRENT_LEGAL_VERSION).eq("privacyVersion", CURRENT_LEGAL_VERSION).maybeSingle(),
    client().from("AgentService").select("id", { count: "exact", head: true }).eq("agentId", agentProfile.id),
  ]);
  const legalRow = legalRes.data as { termsVersion?: string; privacyVersion?: string; acceptedAt?: string } | null;
  const onboarding = buildOnboardingSummary({
    userId: user.id,
    agentId: agentProfile.id,
    mobileVerified: Boolean(user.firebaseUid && user.phone),
    fullName: agentProfile.name ?? user.name,
    profilePhotoPath: agentProfile.profilePhotoPath,
    bio: agentProfile.bio,
    experienceYears: agentProfile.experienceYears,
    experienceLabel: agentProfile.experienceLabel,
    languages: agentProfile.languages,
    legalAccepted: Boolean(legalRow),
    acceptedTermsVersion: legalRow?.termsVersion ?? null,
    acceptedPrivacyVersion: legalRow?.privacyVersion ?? null,
    acceptedAt: legalRow?.acceptedAt ?? null,
    activeServicesCount: svcCountRes.count ?? 0,
    coverageRadius: agentProfile.coverageRadius,
    hourlyRateInr: agentProfile.hourlyRateInr,
    servicesConfiguredAt: agentProfile.servicesConfiguredAt,
    verificationStatus: agentProfile.verificationStatus,
    workType: agentProfile.workType,
  });
  const state = buildAgentVerificationState(agentProfile.id, Boolean(user.firebaseUid && user.phone), agentProfile.verificationStatus, onboarding.legalAccepted && onboarding.profileCompleted && onboarding.servicesConfigured);
  const sessionPair = agentProfile.status !== "SUSPENDED" ? await issuePair({ ...user, AgentProfile: { status: agentProfile.status } }) : null;
  return json({
    ok: true,
    data: {
      ...state,
      onboarding,
      token: sessionPair?.token ?? null,
      refreshToken: sessionPair?.refreshToken ?? null,
      user: {
        id: user.id,
        email: user.email,
        phone: user.phone,
        name: user.name,
        role: user.role,
        agentStatus: agentProfile.verificationStatus,
      },
    },
  });
}

async function agentVerificationStatus(request: Request) {
  const token = request.headers.get("authorization")?.replace(/^Bearer\s+/i, "") ?? null;
  if (!token) return json({ ok: false, error: { code: "UNAUTHORIZED", message: "Authentication token is required." } }, 401);
  try {
    const claims = await verify(token, "access");
    const { data, error } = await client()
      .from("User")
      .select("id,phone,firebaseUid,role,isSuspended,isDeleted,AgentProfile(id,verificationStatus)")
      .eq("id", claims.userId)
      .maybeSingle();
    if (error) throw error;
    const row = data as { id: string; phone: string | null; firebaseUid: string | null; role: string; isSuspended: boolean; isDeleted: boolean; AgentProfile?: { id: string; verificationStatus: string } | { id: string; verificationStatus: string }[] | null } | null;
    const profile = Array.isArray(row?.AgentProfile) ? row?.AgentProfile[0] ?? null : row?.AgentProfile ?? null;
    if (!row || row.isDeleted || row.isSuspended || row.role !== "AGENT" || !profile) {
      return json({ ok: false, error: { code: "FORBIDDEN", message: "Agent profile is unavailable." } }, 403);
    }
    return json({ ok: true, data: buildAgentVerificationState(profile.id, Boolean(row.firebaseUid && row.phone), profile.verificationStatus) });
  } catch {
    return json({ ok: false, error: { code: "UNAUTHORIZED", message: "Invalid or expired access token." } }, 401);
  }
}

export function routePath(url: string) {
  const segments = new URL(url).pathname.split("/").filter(Boolean);
  if (segments[0] === "functions" && segments[1] === "v1") segments.splice(0, 2);
  if (segments[0] === "auth") segments.shift();
  return segments.join("/");
}

export async function handleRequest(request: Request) {
  try {
    const path = routePath(request.url);
    console.info(JSON.stringify({ event: "auth_request", method: request.method, path, buildId: AUTH_BUILD_ID }));
    if (request.method === "GET" && path === "health") return json({ ok: true, data: { service: "bookamigo-auth-edge" } });
    if (request.method === "GET" && path === "me") return await currentProfile(request.headers.get("authorization")?.replace(/^Bearer\s+/i, "") ?? null);
    if (request.method === "GET" && path === "agent/verification-status") return await agentVerificationStatus(request);
    if (request.method !== "POST") return json({ ok: false, error: { code: "METHOD_NOT_ALLOWED", message: "Method not allowed." } }, 405);
    const body = await request.json().catch(() => ({}));
    if (path === "login") return await emailLogin(body, request);
    if (path === "register/check") return await checkRegisterAvailability(body, request);
    if (path === "register") return await emailRegister(body, request);
    if (path === "otp") return await otpExchange(body, request);
    if (path === "agent/mobile/check-registered") return await agentMobileCheckRegistered(body, request);
    if (path === "agent/mobile/verify-firebase") return await agentMobileVerifyFirebase(body, request);
    if (path === "agent/auth/password-login") return await agentPasswordLogin(body, request);
    if (path === "agent/auth/forgot-password/reset") return await agentForgotPasswordReset(body, request);
    if (path === "session" || path === "refresh") return await session(request.headers.get("authorization")?.replace(/^Bearer\s+/i, "") ?? null);
    if (path === "logout") return await logout(request.headers.get("authorization")?.replace(/^Bearer\s+/i, "") ?? null);
    return json({ ok: false, error: { code: "NOT_FOUND", message: "Authentication route not found." } }, 404);
  } catch (err) {
    console.error(JSON.stringify({ event: "auth_error", message: err instanceof Error ? err.message : String(err), buildId: AUTH_BUILD_ID }));
    return json({ ok: false, error: { code: "INTERNAL_ERROR", message: "Authentication service is temporarily unavailable." } }, 500);
  }
}

if (import.meta.main) Deno.serve(handleRequest);
