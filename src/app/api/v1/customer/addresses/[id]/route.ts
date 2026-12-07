import { NextRequest } from 'next/server';
import { db } from '@/lib/db';
import { apiError, apiOk, requireApiAuth } from '@/lib/api/v1';

export async function DELETE(
  req: NextRequest,
  context: { params: Promise<{ id: string }> }
) {
  const auth = await requireApiAuth(req, ['CUSTOMER']);
  if (!auth.ok) return auth.response;

  const { id } = await context.params;
  const addr = await db.address.findUnique({ where: { id } });
  if (!addr) return apiError('NOT_FOUND', 'Address not found.', 404);
  if (addr.userId !== auth.session.userId) {
    return apiError('FORBIDDEN', 'You do not own this address.', 403);
  }

  await db.address.delete({ where: { id } });
  return apiOk({ deleted: true });
}
