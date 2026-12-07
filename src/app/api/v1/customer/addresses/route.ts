import { NextRequest } from 'next/server';
import { z } from 'zod';
import { db } from '@/lib/db';
import { apiOk, parseJsonBody, requireApiAuth } from '@/lib/api/v1';

const createAddressSchema = z.object({
  label: z.string().trim().min(1).max(40),
  line1: z.string().trim().min(1).max(200),
  landmark: z.string().trim().max(100).optional(),
  city: z.string().trim().min(1).max(80),
  pincode: z.string().trim().min(4).max(12),
  lat: z.number().min(-90).max(90).optional(),
  lng: z.number().min(-180).max(180).optional(),
});

export async function GET(req: NextRequest) {
  const auth = await requireApiAuth(req, ['CUSTOMER']);
  if (!auth.ok) return auth.response;

  const addresses = await db.address.findMany({
    where: { userId: auth.session.userId },
    orderBy: [{ isDefault: 'desc' }, { createdAt: 'desc' }],
  });
  return apiOk({ addresses });
}

export async function POST(req: NextRequest) {
  const auth = await requireApiAuth(req, ['CUSTOMER']);
  if (!auth.ok) return auth.response;

  const body = await parseJsonBody(req, createAddressSchema);
  if (!body.ok) return body.response;

  const address = await db.address.create({
    data: {
      userId: auth.session.userId,
      ...body.data,
    },
  });
  return apiOk({ address }, 201);
}
