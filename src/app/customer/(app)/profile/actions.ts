'use server';

import { cookies } from 'next/headers';
import { redirect } from 'next/navigation';
import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';
import { requireAuthenticatedUser, assertOwnershipOrAdmin } from '@/lib/auth';
import type { ActionResult } from '@/lib/actionResult';

export async function saveAddress(
  userId: string,
  data: { label: string; line1: string; city: string; pincode: string; landmark?: string }
): Promise<ActionResult> {
  const session = await requireAuthenticatedUser();
  assertOwnershipOrAdmin(session, userId);
  await db.address.create({
    data: { userId, ...data },
  });
  revalidatePath('/customer/profile');
  return { ok: true };
}

export async function deleteAddress(addressId: string): Promise<ActionResult> {
  const session = await requireAuthenticatedUser();
  const addr = await db.address.findUnique({ where: { id: addressId } });
  if (!addr) return { ok: false, error: 'Address not found.' };
  assertOwnershipOrAdmin(session, addr.userId);
  await db.address.delete({ where: { id: addressId } });
  revalidatePath('/customer/profile');
  return { ok: true };
}

export async function updateProfile(formData: FormData): Promise<void> {
  const session = await requireAuthenticatedUser();
  const name = String(formData.get('name') ?? '').trim();
  if (!name) return;
  await db.user.update({ where: { id: session.userId }, data: { name } });
  await db.customerProfile.updateMany({ where: { userId: session.userId }, data: { name } });
  revalidatePath('/customer/profile');
}

export async function logout(): Promise<void> {
  const jar = await cookies();
  jar.delete('ba_session');
  redirect('/customer/login');
}
