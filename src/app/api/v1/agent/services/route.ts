import { NextRequest } from 'next/server';
import { z } from 'zod';
import { db } from '@/lib/db';
import { apiError, apiOk, parseJsonBody, requireApiAuth } from '@/lib/api/v1';

const addServiceSchema = z.object({
  serviceId: z.string().min(1),
  price: z.number().int().positive(),
});

export async function GET(req: NextRequest) {
  const auth = await requireApiAuth(req, ['AGENT']);
  if (!auth.ok) return auth.response;

  const services = await db.agentService.findMany({
    where: { agentId: auth.session.userId },
    include: { service: true },
  });
  return apiOk({ services });
}

export async function POST(req: NextRequest) {
  const auth = await requireApiAuth(req, ['AGENT']);
  if (!auth.ok) return auth.response;

  const body = await parseJsonBody(req, addServiceSchema);
  if (!body.ok) return body.response;

  const svc = await db.service.findUnique({ where: { id: body.data.serviceId } });
  if (!svc || !svc.isActive) {
    return apiError('NOT_FOUND', 'Service not found or inactive.', 404);
  }

  const offering = await db.agentService.upsert({
    where: { agentId_serviceId: { agentId: auth.session.userId, serviceId: svc.id } },
    update: { price: body.data.price, isActive: true },
    create: { agentId: auth.session.userId, serviceId: svc.id, price: body.data.price, isActive: true },
  });
  return apiOk({ offering }, 201);
}
