import { apiError, apiOk, requireApiAuth } from '@/lib/api/v1';
import { getPublicEnv } from '@/lib/env';
import { NextRequest } from 'next/server';
import { SignJWT } from 'jose';

export async function GET(req: NextRequest) {
  const auth = await requireApiAuth(req);
  if (!auth.ok) return auth.response;
  const env = getPublicEnv();
  const server = (await import('@/lib/env')).getServerEnv();
  if (!env.NEXT_PUBLIC_SUPABASE_URL || !env.NEXT_PUBLIC_SUPABASE_ANON_KEY || !server.SUPABASE_JWT_SECRET) {
    return apiError('PROVIDER_UNAVAILABLE', 'Realtime is not configured for this environment.', 503);
  }
  const realtimeToken = await new SignJWT({ role: 'authenticated' })
    .setProtectedHeader({ alg: 'HS256', typ: 'JWT' })
    .setSubject(auth.session.userId)
    .setIssuedAt()
    .setExpirationTime('5m')
    .sign(new TextEncoder().encode(server.SUPABASE_JWT_SECRET));
  return apiOk({
    url: env.NEXT_PUBLIC_SUPABASE_URL,
    anonKey: env.NEXT_PUBLIC_SUPABASE_ANON_KEY,
    realtimeToken,
  });
}
