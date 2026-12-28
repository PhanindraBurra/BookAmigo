import { NextRequest } from 'next/server';
import { z } from 'zod';
import { db } from '@/lib/db';
import { apiError, apiOk, parseJsonBody, parsePagination, requireApiAuth } from '@/lib/api/v1';
import { calculatePlatformFeePaise } from '@/lib/pricing';

const createBookingSchema = z.object({
  serviceId: z.string().min(1),
  agentId: z.string().min(1).optional(),
  addressId: z.string().min(1),
  scheduledAt: z.string().datetime(),
  durationMins: z.number().int().min(30).max(480).default(60),
  notes: z.string().max(500).optional(),
  paymentMode: z.enum(['PREPAID_ONLINE']).optional(),
  idempotencyKey: z.string().trim().min(16).max(128).optional(),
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

  if (service.basePrice <= 0 || service.isPricePending) {
    return apiError('VALIDATION_ERROR', 'This service requires a consultation quote first. Please book the Consultation service.', 400);
  }

  // Fixed-price service catalog (no hourly multiplication).
  const serviceSubtotal = service.basePrice;
  const platformFeePaise = calculatePlatformFeePaise(serviceSubtotal);
  const totalAmount = serviceSubtotal + platformFeePaise;
  const idempotencyKey = body.data.idempotencyKey ?? req.headers.get('idempotency-key') ?? null;
  try {
    const booking = await db.$transaction(async (tx) => {
      if (idempotencyKey) {
        const existing = await tx.booking.findUnique({ where: { customerId_idempotencyKey: { customerId: auth.session.userId, idempotencyKey } } });
        if (existing) return existing;
      }
      return tx.booking.create({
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
          idempotencyKey,
        },
      });
    }, { isolationLevel: 'Serializable' });

    return apiOk({ booking }, 201);
  } catch (error) {
    if (String(error).includes('Unique constraint')) return apiError('CONFLICT', 'This booking request was already submitted.', 409);
    throw error;
  }
}
