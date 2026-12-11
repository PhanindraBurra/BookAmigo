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

  const aggregate = await db.walletTransaction.aggregate({ where: { userId: auth.session.userId }, _sum: { amount: true } });
  const balancePaise = aggregate._sum.amount ?? 0;
  return apiOk({ balancePaise, transactions });
}
