import { NextRequest } from 'next/server';
import { z } from 'zod';
import { db } from '@/lib/db';
import { apiError, apiOk, parseJsonBody, requireApiAuth } from '@/lib/api/v1';
import { maskPayoutAccount } from '@/lib/payouts';

const schema = z.union([
  z.object({ type: z.literal('UPI'), upiId: z.string().trim().regex(/^[\w.-]+@[\w.-]+$/, 'Enter a valid UPI ID.') }),
  z.object({ type: z.literal('BANK'), accountNumber: z.string().regex(/^\d{9,18}$/), ifsc: z.string().trim().regex(/^[A-Z]{4}0[A-Z0-9]{6}$/, 'Enter a valid IFSC code.') }),
]);

export async function GET(req: NextRequest) {
  const auth = await requireApiAuth(req, ['AGENT']);
  if (!auth.ok) return auth.response;
  const agent = await db.agentProfile.findUnique({ where: { userId: auth.session.userId }, select: { payoutAccount: true } });
  return apiOk({ payoutMethod: agent?.payoutAccount ? maskPayoutAccount(agent.payoutAccount) : null });
}

export async function PUT(req: NextRequest) {
  const auth = await requireApiAuth(req, ['AGENT']);
  if (!auth.ok) return auth.response;
  const body = await parseJsonBody(req, schema);
  if (!body.ok) return body.response;
  if (body.data.type === 'BANK') {
    // Never persist raw bank credentials or pretend that last-four storage is
    // a payout integration. A provider reference/encrypted vault is required.
    return apiError('PAYOUT_PROVIDER_UNAVAILABLE', 'Bank payout setup is unavailable until the approved payout provider is configured.', 503);
  }
  const normalized = `UPI:${body.data.upiId}`;
  const agent = await db.agentProfile.update({ where: { userId: auth.session.userId }, data: { payoutAccount: normalized }, select: { payoutAccount: true } });
  return apiOk({ payoutMethod: maskPayoutAccount(agent.payoutAccount) });
}
