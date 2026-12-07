import { NextRequest } from 'next/server';
import { z } from 'zod';
import { db } from '@/lib/db';
import { apiError, apiOk, parseJsonBody, parsePagination, requireApiAuth } from '@/lib/api/v1';

const createBookingSchema = z.object({
  serviceId: z.string().min(1),
  agentId: z.string().min(1).optional(),
  addressId: z.string().min(1),
  scheduledAt: z.string().datetime(),
  durationMins: z.number().int().min(30).max(480).default(60),
  notes: z.string().max(500).optional(),
});

export async function GET(req: NextRequest) {
  const auth = await requireApiAuth(req, ['CUSTOMER']);
  if (!auth.ok) return auth.response;

  const { page, limit, skip } = parsePagination(req);
  const where = { customerId: auth.session.userId };

  const [bookings, total] = await Promise.all([
    db.booking.findMany({
      where,
      include: {
        service: { select: { id: true, name: true, basePrice: true } },
        agent: { select: { id: true, name: true } },
        payments: true,
      },
      orderBy: { createdAt: 'desc' },
      skip,
      take: limit,
    }),
    db.booking.count({ where }),
  ]);

  return apiOk({ bookings, pagination: { page, limit, total } });
}

export async function POST(req: NextRequest) {
  const auth = await requireApiAuth(req, ['CUSTOMER']);
  if (!auth.ok) return auth.response;

  const body = await parseJsonBody(req, createBookingSchema);
  if (!body.ok) return body.response;

  const [service, address] = await Promise.all([
    db.service.findUnique({ where: { id: body.data.serviceId } }),
    db.address.findUnique({ where: { id: body.data.addressId } }),
  ]);

  if (!service || !service.isActive) {
    return apiError('NOT_FOUND', 'Service not found or inactive.', 404);
  }
  if (!address || address.userId !== auth.session.userId) {
    return apiError('FORBIDDEN', 'Invalid address.', 403);
  }

  const totalAmount = Math.round((service.basePrice * body.data.durationMins) / 60);
  const booking = await db.booking.create({
    data: {
      customerId: auth.session.userId,
      agentId: body.data.agentId ?? null,
      serviceId: service.id,
      addressId: address.id,
      scheduledAt: new Date(body.data.scheduledAt),
      durationMins: body.data.durationMins,
      hourlyRate: service.basePrice,
      totalAmount,
      notes: body.data.notes ?? null,
      status: 'PENDING_PAYMENT',
    },
  });

  return apiOk({ booking }, 201);
}
