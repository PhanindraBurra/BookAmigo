'use server';

import { cookies } from 'next/headers';
import { revalidatePath } from 'next/cache';

export async function setNearAddress(addressId: string): Promise<{ error?: string }> {
  const jar = await cookies();
  jar.set('ba_near_address', addressId, {
    httpOnly: true,
    sameSite: 'lax',
    path: '/',
  });
  revalidatePath('/customer/home');
  return {};
}
