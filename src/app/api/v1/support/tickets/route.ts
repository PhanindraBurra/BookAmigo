import { NextRequest } from 'next/server';
import { z } from 'zod';
import { db } from '@/lib/db';
import { apiError, apiOk, parseJsonBody, requireApiAuth } from '@/lib/api/v1';

const ticketSchema = z.object({
  subject: z.string().trim().min(3).max(120),
  message: z.string().trim().min(10).max(2000),
  bookingId: z.string().min(1).optional(),
});

export async function GET(req: NextRequest) {
  const auth = await requireApiAuth(req, ['CUSTOMER', 'AGENT']);
  if (!auth.ok) return auth.response;
  const tickets = await db.supportTicket.findMany({ where: { userId: auth.session.userId }, orderBy: { createdAt: 'desc' } });
  return apiOk({ tickets });
}

export async function POST(req: NextRequest) {
  const auth = await requireApiAuth(req, ['CUSTOMER', 'AGENT']);
  if (!auth.ok) return auth.response;
  const body = await parseJsonBody(req, ticketSchema);
  if (!body.ok) return body.response;
  if (body.data.bookingId) {
    const booking = await db.booking.findUnique({ where: { id: body.data.bookingId }, select: { customerId: true, agent: { select: { userId: true } } } });
    if (!booking || (booking.customerId !== auth.session.userId && booking.agent?.userId !== auth.session.userId)) {
      return apiError('FORBIDDEN', 'Booking reference is not available for this account.', 403);
    }
  }
  const ticket = await db.supportTicket.create({ data: { userId: auth.session.userId, ...body.data } });
  return apiOk({ ticket }, 201);
}
