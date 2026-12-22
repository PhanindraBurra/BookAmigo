import { NextRequest } from 'next/server';
import { z } from 'zod';
import { apiError, apiOk, parseJsonBody } from '@/lib/api/v1';
import { db } from '@/lib/db';

const checkRegisteredSchema = z.object({
  phone: z.string().trim().regex(/^\+[1-9]\d{6,14}$/, 'Enter a valid mobile number with country code.'),
});

const checkWindowMs = 60_000;
const checkMax = 10;

async function isRateLimited(ip: string): Promise<boolean> {
  const key = `agent-mobile-check:${ip}`;
  const cutoff = new Date(Date.now() - checkWindowMs);
  const rows = await db.$queryRaw<Array<{ count: number }>>`
    INSERT INTO "OtpRateLimit" ("key", "count", "windowStart")
    VALUES (${key}, 1, NOW())
    ON CONFLICT ("key") DO UPDATE
      SET "count" = CASE
            WHEN "OtpRateLimit"."windowStart" < ${cutoff} THEN 1
            ELSE "OtpRateLimit"."count" + 1
          END,
          "windowStart" = CASE
            WHEN "OtpRateLimit"."windowStart" < ${cutoff} THEN NOW()
            ELSE "OtpRateLimit"."windowStart"
          END
    RETURNING "count";
  `;
  return (rows[0]?.count ?? 1) > checkMax;
}

export async function POST(req: NextRequest) {
  const clientIp =
    req.headers.get('x-forwarded-for')?.split(',')[0]?.trim() || 'unknown';
  if (await isRateLimited(clientIp)) {
    return apiError(
      'RATE_LIMITED',
      'Too many login attempts. Please wait a minute and try again.',
      429
    );
  }

  const body = await parseJsonBody(req, checkRegisteredSchema);
  if (!body.ok) return body.response;

  const user = await db.user.findUnique({
    where: { phone: body.data.phone },
    include: { agentProfile: { select: { id: true, verificationStatus: true } } },
  });

  if (!user) {
    return apiError(
      'NOT_FOUND',
      'No Agent account is registered for this mobile number. Please register as an Agent first.',
      404
    );
  }

  if (user.role === 'ADMIN' || user.isDeleted || user.isSuspended) {
    return apiError('FORBIDDEN', 'This account is inactive or cannot sign in as an Agent.', 403);
  }

  if (user.role !== 'AGENT' || !user.agentProfile) {
    return apiError(
      'FORBIDDEN',
      'This mobile number is not registered as a BookAmigo Agent. Please complete Agent registration first.',
      403
    );
  }

  return apiOk({
    registered: true,
    verificationStatus: user.agentProfile.verificationStatus,
    agentId: user.agentProfile.id,
  });
}
