import { SignJWT, jwtVerify } from 'jose';
import bcrypt from 'bcryptjs';
import { requireServerSecret } from './env';

export type AppRole = 'CUSTOMER' | 'AGENT' | 'ADMIN' | 'REVIEWER';

export interface SessionPayload {
  sub: string;
  userId: string;
  role: AppRole;
  isSuperAdmin?: boolean;
  isSuspended?: boolean;
  agentStatus?: 'PENDING' | 'APPROVED' | 'REJECTED' | 'SUSPENDED';
}

const SESSION_TTL = '7d';

function getJwtKey(): Uint8Array {
  const secret = requireServerSecret('JWT_SECRET');
  return new TextEncoder().encode(secret);
}

export async function hashPassword(plain: string): Promise<string> {
  if (!plain || plain.length < 8) {
    throw new Error('Password must be at least 8 characters.');
  }
  return bcrypt.hash(plain, 12);
}

export async function verifyPassword(plain: string, hash: string): Promise<boolean> {
  if (!plain || !hash) return false;
  return bcrypt.compare(plain, hash);
}

export async function signSessionToken(payload: SessionPayload): Promise<string> {
  return new SignJWT({
    role: payload.role,
    isSuperAdmin: Boolean(payload.isSuperAdmin),
    isSuspended: Boolean(payload.isSuspended),
    agentStatus: payload.agentStatus,
  })
    .setProtectedHeader({ alg: 'HS256' })
    .setSubject(payload.sub)
    .setIssuedAt()
    .setExpirationTime(SESSION_TTL)
    .sign(getJwtKey());
}

export async function verifySessionToken(token: string): Promise<SessionPayload> {
  if (!token) {
    throw new Error('Authentication token is required.');
  }
  const { payload } = await jwtVerify(token, getJwtKey(), {
    algorithms: ['HS256'],
  });
  if (!payload.sub || !payload.role) {
    throw new Error('Invalid session payload.');
  }
  return {
    sub: payload.sub,
    userId: payload.sub,
    role: payload.role as AppRole,
    isSuperAdmin: Boolean(payload.isSuperAdmin),
    isSuspended: Boolean(payload.isSuspended),
    agentStatus: payload.agentStatus as SessionPayload['agentStatus'],
  };
}

export function assertActiveSession(session: SessionPayload): SessionPayload {
  if (session.isSuspended) {
    throw new Error('Account is suspended.');
  }
  return session;
}

export function assertRole(session: SessionPayload, allowed: AppRole[]): SessionPayload {
  assertActiveSession(session);
  if (!allowed.includes(session.role)) {
    throw new Error('Forbidden: insufficient role.');
  }
  if (session.role === 'AGENT' && session.agentStatus !== 'APPROVED') {
    throw new Error('Forbidden: professional account is not approved.');
  }
  return session;
}

export function assertOwnershipOrAdmin(session: SessionPayload, ownerId: string): SessionPayload {
  assertActiveSession(session);
  if (session.role === 'ADMIN') return session;
  if (session.sub !== ownerId) {
    throw new Error('Forbidden: resource ownership mismatch.');
  }
  return session;
}

export async function getSession(): Promise<SessionPayload | null> {
  try {
    const { cookies } = await import('next/headers');
    const jar = await cookies();
    const token = jar.get('ba_session')?.value;
    if (!token) return null;
    return await verifySessionToken(token);
  } catch {
    return null;
  }
}

export async function requireAuthenticatedUser(): Promise<SessionPayload> {
  const session = await getSession();
  if (!session) {
    throw new Error('Unauthorized: authentication required.');
  }
  const { db } = await import('./db');
  const user = await db.user.findUnique({
    where: { id: session.sub },
    include: { agentProfile: true },
  });
  if (!user || user.isSuspended || user.isDeleted) {
    throw new Error('Unauthorized: account is inactive or suspended.');
  }
  return {
    sub: user.id,
    userId: user.id,
    role: user.role,
    isSuperAdmin: Boolean(user.isSuperAdmin),
    isSuspended: user.isSuspended,
    agentStatus: user.agentProfile?.status,
  };
}

export async function requireAdmin(): Promise<SessionPayload> {
  const user = await requireAuthenticatedUser();
  return assertRole(user, ['ADMIN']);
}

export async function requireSuperAdmin(): Promise<SessionPayload> {
  const user = await requireAuthenticatedUser();
  assertRole(user, ['ADMIN']);
  if (!user.isSuperAdmin) {
    throw new Error('Forbidden: Super Admin permission is required.');
  }
  return user;
}

export async function requireApprovedAgent(): Promise<SessionPayload> {
  const user = await requireAuthenticatedUser();
  return assertRole(user, ['AGENT']);
}
