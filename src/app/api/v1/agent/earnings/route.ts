import { NextRequest } from 'next/server';
import { db } from '@/lib/db';
import { apiOk, requireApiAuth } from '@/lib/api/v1';
import { payoutTotals } from '@/lib/payouts';

export async function GET(req: NextRequest) {
  const auth = await requireApiAuth(req, ['AGENT']);
  if (!auth.ok) return auth.response;

  const payouts = await db.payout.findMany({
    where: { agentId: auth.session.userId },
    orderBy: { createdAt: 'desc' },
    take: 50,
  });

  const aggregate = await db.payout.aggregate({ where: { agentId: auth.session.userId }, _sum: { amount: true }, _count: { _all: true } });
  const totals = payoutTotals(payouts);
  totals.totalPaise = aggregate._sum.amount ?? totals.totalPaise;
  totals.paidPaise = (await db.payout.aggregate({ where: { agentId: auth.session.userId, status: 'PAID' }, _sum: { amount: true } }))._sum.amount ?? totals.paidPaise;
  totals.pendingPaise = (await db.payout.aggregate({ where: { agentId: auth.session.userId, status: { in: ['PENDING', 'PROCESSING'] } }, _sum: { amount: true } }))._sum.amount ?? totals.pendingPaise;
  return apiOk({ totals, payouts });
}
