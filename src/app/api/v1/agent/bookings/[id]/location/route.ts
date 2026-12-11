import { NextRequest } from 'next/server';
import { z } from 'zod';
import { db } from '@/lib/db';
import { apiError, apiOk, parseJsonBody, requireApiAuth } from '@/lib/api/v1';
import { isValidCoordinates } from '@/lib/geo';

const locationSchema = z.object({
  latitude: z.number().finite(),
  longitude: z.number().finite(),
  recordedAt: z.string().datetime(),
});

const activeStatuses = new Set(['ASSIGNED', 'IN_PROGRESS']);

export async function POST(req: NextRequest, context: { params: Promise<{ id: string }> }) {
  const auth = await requireApiAuth(req, ['AGENT']);
  if (!auth.ok) return auth.response;
  const body = await parseJsonBody(req, locationSchema);
  if (!body.ok) return body.response;
  if (!isValidCoordinates(body.data.latitude, body.data.longitude)) {
    return apiError('VALIDATION_ERROR', 'Invalid location coordinates.', 400);
  }
  const recordedAt = new Date(body.data.recordedAt);
  if (recordedAt.getTime() > Date.now() + 60_000 || Date.now() - recordedAt.getTime() > 10 * 60_000) {
    return apiError('VALIDATION_ERROR', 'Location timestamp is outside the allowed window.', 400);
  }

  const { id } = await context.params;
  const booking = await db.booking.findUnique({ where: { id }, select: { agent: { select: { userId: true } }, status: true } });
  if (!booking || booking.agent?.userId !== auth.session.userId) return apiError('FORBIDDEN', 'Access denied.', 403);
  if (!activeStatuses.has(booking.status)) return apiError('CONFLICT', 'Location sharing is not active for this booking.', 409);

  const current = await db.liveLocation.findUnique({ where: { bookingId: id }, select: { recordedAt: true } });
  if (current && current.recordedAt >= recordedAt) return apiOk({ accepted: false, reason: 'STALE_UPDATE' });
  await db.liveLocation.upsert({
    where: { bookingId: id },
    create: { bookingId: id, agentId: auth.session.userId, latitude: body.data.latitude, longitude: body.data.longitude, recordedAt },
    update: { agentId: auth.session.userId, latitude: body.data.latitude, longitude: body.data.longitude, recordedAt },
  });
  return apiOk({ accepted: true, recordedAt });
}
