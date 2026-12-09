import { apiError, apiOk, requireApiAuth } from '@/lib/api/v1';
import { getPublicEnv } from '@/lib/env';
import { NextRequest } from 'next/server';

export async function GET(req: NextRequest) {
  const auth = await requireApiAuth(req);
  if (!auth.ok) return auth.response;
  const env = getPublicEnv();
  if (!env.NEXT_PUBLIC_SUPABASE_URL || !env.NEXT_PUBLIC_SUPABASE_ANON_KEY) {
    return apiError('PROVIDER_UNAVAILABLE', 'Realtime is not configured for this environment.', 503);
  }
  return apiOk({
    url: env.NEXT_PUBLIC_SUPABASE_URL,
    anonKey: env.NEXT_PUBLIC_SUPABASE_ANON_KEY,
  });
}
