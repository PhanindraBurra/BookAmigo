import { NextRequest } from 'next/server';
import { apiError, apiOk, requireApiAuth } from '@/lib/api/v1';
import { db } from '@/lib/db';

export async function DELETE(req: NextRequest) {
  const auth = await requireApiAuth(req, ['CUSTOMER', 'AGENT']);
  if (!auth.ok) return auth.response;

  const active = await db.booking.count({
    where: {
      OR: [{ customerId: auth.session.userId }, { agent: { userId: auth.session.userId } }],
      status: { in: ['PENDING_PAYMENT', 'AWAITING_AGENT', 'ACCEPTED', 'ASSIGNED', 'IN_PROGRESS'] },
    },
  });
  if (active > 0) return apiError('CONFLICT', 'Complete or resolve active bookings before deleting your account.', 409);

  // Retain booking/financial records for legal and ledger integrity, while
  // removing direct account identifiers and credentials atomically.
  await db.$transaction(async (tx) => {
    await tx.user.update({
      where: { id: auth.session.userId },
      data: { email: null, phone: null, firebaseUid: null, passwordHash: null, name: 'Deleted account', isDeleted: true },
    });
    await tx.customerProfile.updateMany({ where: { userId: auth.session.userId }, data: { name: null, phone: null } });
    await tx.agentProfile.updateMany({ where: { userId: auth.session.userId }, data: { name: 'Deleted account', bio: null } });
    await tx.deviceToken.deleteMany({ where: { userId: auth.session.userId } });
  });
  return apiOk({ deleted: true });
}
