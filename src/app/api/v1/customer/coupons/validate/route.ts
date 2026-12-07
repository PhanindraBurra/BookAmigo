import { NextRequest } from 'next/server';
import { z } from 'zod';
import { db } from '@/lib/db';
import { apiError, apiOk, parseJsonBody, requireApiAuth } from '@/lib/api/v1';

const couponSchema = z.object({
  code: z.string().trim().min(1).max(32),
});

export async function POST(req: NextRequest) {
  const auth = await requireApiAuth(req, ['CUSTOMER']);
  if (!auth.ok) return auth.response;

  const body = await parseJsonBody(req, couponSchema);
  if (!body.ok) return body.response;

  const now = new Date();
  const coupon = await db.coupon.findFirst({
    where: {
      code: body.data.code.toUpperCase(),
      active: true,
      OR: [{ validFrom: null }, { validFrom: { lte: now } }],
      AND: [{ OR: [{ validTo: null }, { validTo: { gte: now } }] }],
    },
  });

  if (!coupon) {
    return apiError('NOT_FOUND', 'Coupon is invalid or expired.', 404);
  }

  return apiOk({
    coupon: {
      id: coupon.id,
      code: coupon.code,
      type: coupon.type,
      value: coupon.value,
      minOrder: coupon.minOrder,
      maxDiscount: coupon.maxDiscount,
    },
  });
}
