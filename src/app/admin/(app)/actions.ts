'use server';

import { cookies } from 'next/headers';
import { redirect } from 'next/navigation';

export async function adminLogout(): Promise<void> {
  const jar = await cookies();
  jar.delete('ba_session');
  redirect('/admin/login');
}
