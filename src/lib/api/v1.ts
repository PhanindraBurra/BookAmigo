import { NextResponse, type NextRequest } from 'next/server.js';
import { z } from 'zod';
import { db } from '../db';
import { verifySessionToken, type AppRole, type SessionPayload } from '../auth';

export interface ApiSuccess<T> {
  ok: true;
  data: T;
}

export interface ApiErrorBody {
  ok: false;
  error: {
    code: string;
    message: string;
    details?: unknown;
  };
}

export function apiOk<T>(data: T, status = 200): NextResponse<ApiSuccess<T>> {
  return NextResponse.json({ ok: true, data }, { status });
}

export function apiError(
  code: string,
  message: string,
  status = 400,
  details?: unknown
): NextResponse<ApiErrorBody> {
  return NextResponse.json(
    { ok: false, error: { code, message, ...(details !== undefined ? { details } : {}) } },
    { status }
  );
}

const MAX_BODY_BYTES = 64 * 1024;

export async function parseJsonBody<T>(
  req: NextRequest,
  schema: z.ZodType<T>
): Promise<{ ok: true; data: T } | { ok: false; response: NextResponse<ApiErrorBody> }> {
  const len = Number(req.headers.get('content-length') ?? 0);
  if (len > MAX_BODY_BYTES) {
    return {
      ok: false,
      response: apiError('PAYLOAD_TOO_LARGE', 'Request body exceeds 64KB limit.', 413),
    };
  }
  let raw: unknown;
  try {
    raw = await req.json();
  } catch {
    return { ok: false, response: apiError('INVALID_JSON', 'Malformed JSON body.', 400) };
  }
  const parsed = schema.safeParse(raw);
  if (!parsed.success) {
    return {
      ok: false,
      response: apiError('VALIDATION_ERROR', 'Invalid request payload.', 400, parsed.error.flatten()),
    };
  }
  return { ok: true, data: parsed.data };
}

export function parsePagination(req: NextRequest): { page: number; limit: number; skip: number } {
  const url = new URL(req.url);
  const page = Math.max(1, Number.parseInt(url.searchParams.get('page') ?? '1', 10) || 1);
  const limit = Math.min(50, Math.max(1, Number.parseInt(url.searchParams.get('limit') ?? '20', 10) || 20));
  return { page, limit, skip: (page - 1) * limit };
}

export async function requireApiAuth(
  req: NextRequest,
  allowedRoles?: AppRole[]
): Promise<{ ok: true; session: SessionPayload } | { ok: false; response: NextResponse<ApiErrorBody> }> {
  const authHeader = req.headers.get('authorization');
  const bearer = authHeader?.startsWith('Bearer ') ? authHeader.slice(7).trim() : null;
  const cookieToken = req.cookies.get('ba_session')?.value ?? null;
  const token = bearer || cookieToken;

  if (!token) {
    return { ok: false, response: apiError('UNAUTHORIZED', 'Authentication required.', 401) };
  }

  let payload: SessionPayload;
  try {
    payload = await verifySessionToken(token);
  } catch {
    return { ok: false, response: apiError('UNAUTHORIZED', 'Invalid or expired session token.', 401) };
  }

  const user = await db.user.findUnique({
    where: { id: payload.userId },
    select: {
      id: true,
      role: true,
      isSuspended: true,
      isDeleted: true,
      agentProfile: { select: { status: true } },
    },
  });

  if (!user || user.isSuspended || user.isDeleted) {
    return { ok: false, response: apiError('FORBIDDEN', 'Account is inactive or suspended.', 403) };
  }

  const resolvedRole = user.role as AppRole;
  if (allowedRoles && !allowedRoles.includes(resolvedRole)) {
    return { ok: false, response: apiError('FORBIDDEN', 'Insufficient role permissions.', 403) };
  }

  return {
    ok: true,
    session: {
      sub: user.id,
      userId: user.id,
      role: resolvedRole,
      isSuspended: user.isSuspended,
      agentStatus: user.agentProfile?.status,
    },
  };
}
