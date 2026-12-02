'use server';

import { cookies } from 'next/headers';
import { redirect } from 'next/navigation';
import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';
import { requireAuthenticatedUser, assertOwnershipOrAdmin } from '@/lib/auth';

export async function saveAddress(
  userId: string,
  data: { label: string; line1: string; city: string; pincode: string; landmark?: string }
): Promise<{ error?: string }> {
  const session = await requireAuthenticatedUser();
  assertOwnershipOrAdmin(session, userId);
  await db.address.create({
    data: { userId, ...data },
  });
  revalidatePath('/customer/profile');
  return {};
}

export async function deleteAddress(addressId: string): Promise<{ error?: string }> {
  const session = await requireAuthenticatedUser();
  const addr = await db.address.findUnique({ where: { id: addressId } });
  if (!addr) return { error: 'Address not found.' };
  assertOwnershipOrAdmin(session, addr.userId);
  await db.address.delete({ where: { id: addressId } });
  revalidatePath('/customer/profile');
  return {};
}

export async function updateProfile(userId: string, name: string): Promise<{ error?: string }> {
  const session = await requireAuthenticatedUser();
  assertOwnershipOrAdmin(session, userId);
  await db.user.update({ where: { id: userId }, data: { name } });
  revalidatePath('/customer/profile');
  return {};
}

export async function logout(): Promise<void> {
  const jar = await cookies();
  jar.delete('ba_session');
  redirect('/customer/login');
}
