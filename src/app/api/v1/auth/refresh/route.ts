import { NextRequest } from 'next/server';
import { signSessionToken } from '@/lib/auth';
import { apiOk, requireApiAuth } from '@/lib/api/v1';

export async function POST(req: NextRequest) {
  const auth = await requireApiAuth(req);
  if (!auth.ok) return auth.response;

  const token = await signSessionToken(auth.session);
  return apiOk({ token });
}
