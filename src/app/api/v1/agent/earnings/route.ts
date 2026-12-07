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

  const totals = payoutTotals(payouts);
  return apiOk({ totals, payouts });
}
