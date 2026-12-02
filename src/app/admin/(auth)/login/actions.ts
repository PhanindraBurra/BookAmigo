'use server';

import { cookies } from 'next/headers';
import { redirect } from 'next/navigation';
import { db } from '@/lib/db';
import { signSessionToken, verifyPassword } from '@/lib/auth';

export async function adminLogin(
  _prev: unknown,
  formData: FormData
): Promise<{ error?: string }> {
  const email = String(formData.get('email') ?? '').trim().toLowerCase();
  const password = String(formData.get('password') ?? '');
  if (!email || !password) {
    return { error: 'Email and password are required.' };
  }
  const user = await db.user.findUnique({ where: { email } });
  if (!user || user.role !== 'ADMIN' || !user.passwordHash || user.isSuspended) {
    return { error: 'Invalid administrator credentials.' };
  }
  const valid = await verifyPassword(password, user.passwordHash);
  if (!valid) {
    return { error: 'Invalid administrator credentials.' };
  }
  const token = await signSessionToken({ sub: user.id, role: 'ADMIN' });
  const jar = await cookies();
  jar.set('ba_session', token, {
    httpOnly: true,
    sameSite: 'lax',
    secure: process.env.NODE_ENV === 'production',
    path: '/',
  });
  redirect('/admin/dashboard');
}
