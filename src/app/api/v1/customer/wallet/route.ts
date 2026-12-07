import { NextRequest } from 'next/server';
import { db } from '@/lib/db';
import { apiOk, requireApiAuth } from '@/lib/api/v1';

export async function GET(req: NextRequest) {
  const auth = await requireApiAuth(req, ['CUSTOMER']);
  if (!auth.ok) return auth.response;

  const transactions = await db.walletTransaction.findMany({
    where: { userId: auth.session.userId },
    orderBy: { createdAt: 'desc' },
    take: 50,
  });

  const balancePaise = transactions.reduce((sum, t) => sum + t.amount, 0);
  return apiOk({ balancePaise, transactions });
}
