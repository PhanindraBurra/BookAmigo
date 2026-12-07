'use server';

import { cookies } from 'next/headers';
import { redirect } from 'next/navigation';
import { db } from '@/lib/db';
import { hashPassword, signSessionToken, verifyPassword } from '@/lib/auth';

export async function emailAuth(
  _prev: unknown,
  formData: FormData
): Promise<{ error?: string }> {
  const email = String(formData.get('email') ?? '').trim().toLowerCase();
  const password = String(formData.get('password') ?? '');
  const mode = String(formData.get('mode') ?? 'login');

  if (!email || !password) {
    return { error: 'Email and password are required.' };
  }

  if (mode === 'register') {
    const existing = await db.user.findUnique({ where: { email } });
    if (existing) {
      return { error: 'An account with this email already exists.' };
    }
    const passwordHash = await hashPassword(password);
    const user = await db.user.create({
      data: { email, passwordHash, role: 'CUSTOMER' },
    });
    const token = await signSessionToken({ sub: user.id, userId: user.id, role: 'CUSTOMER' });
    const jar = await cookies();
    jar.set('ba_session', token, {
      httpOnly: true,
      sameSite: 'lax',
      secure: process.env.NODE_ENV === 'production',
      path: '/',
    });
    redirect('/customer/home');
  }

  const user = await db.user.findUnique({ where: { email } });
  if (!user || !user.passwordHash || user.isSuspended) {
    return { error: 'Invalid email or password.' };
  }
  const valid = await verifyPassword(password, user.passwordHash);
  if (!valid) {
    return { error: 'Invalid email or password.' };
  }
  const token = await signSessionToken({ sub: user.id, userId: user.id, role: user.role });
  const jar = await cookies();
  jar.set('ba_session', token, {
    httpOnly: true,
    sameSite: 'lax',
    secure: process.env.NODE_ENV === 'production',
    path: '/',
  });
  redirect('/customer/home');
}

export async function startCustomerPhoneLogin(): Promise<{ ok: false; error: string }> {
  return { ok: false, error: 'Phone OTP authentication is disabled. Use email/password login.' };
}

export async function finishCustomerPhoneLogin(): Promise<{ ok: false; error: string }> {
  return { ok: false, error: 'Phone OTP authentication is disabled.' };
}

export async function requestCustomerOtp(): Promise<{ ok: false; error: string }> {
  return { ok: false, error: 'OTP provider is not configured.' };
}

export async function verifyCustomerOtp(): Promise<{ ok: false; error: string }> {
  return { ok: false, error: 'OTP verification is disabled.' };
}
