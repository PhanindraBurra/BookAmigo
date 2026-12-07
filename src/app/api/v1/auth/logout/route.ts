import { cookies } from 'next/headers';
import { apiOk } from '@/lib/api/v1';

export async function POST() {
  const jar = await cookies();
  jar.delete('ba_session');
  return apiOk({ loggedOut: true });
}
