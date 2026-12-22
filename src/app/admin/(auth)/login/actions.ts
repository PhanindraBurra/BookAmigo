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
  let user;
  try {
    user = await db.user.findUnique({ where: { email } });
  } catch {
    return { error: 'Administrator sign-in is temporarily unavailable. Please try again shortly.' };
  }
  if (!user || user.role !== 'ADMIN' || !user.passwordHash || user.isSuspended || user.isDeleted) {
    return { error: 'Invalid administrator credentials.' };
  }
  const valid = await verifyPassword(password, user.passwordHash);
  if (!valid) {
    return { error: 'Invalid administrator credentials.' };
  }
  const token = await signSessionToken({
    sub: user.id,
    userId: user.id,
    role: 'ADMIN',
    isSuperAdmin: Boolean(user.isSuperAdmin),
  });
  const jar = await cookies();
  jar.set('ba_session', token, {
    httpOnly: true,
    sameSite: 'lax',
    secure: process.env.NODE_ENV === 'production',
    path: '/',
  });
  redirect('/admin/dashboard');
}

export async function startReviewerPhoneLogin(): Promise<{ error: string }> {
  return { error: 'Phone OTP authentication is disabled. Use administrator email/password login.' };
}

export async function finishReviewerPhoneLogin(): Promise<{ error: string }> {
  return { error: 'Phone OTP authentication is disabled.' };
}

export async function requestReviewerOtp(): Promise<{ error: string }> {
  return { error: 'OTP provider is not configured.' };
}

export async function verifyReviewerOtp(): Promise<{ error: string }> {
  return { error: 'OTP verification is disabled.' };
}
