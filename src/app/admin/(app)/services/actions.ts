'use server';

import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';
import { requireAdmin } from '@/lib/auth';

export async function toggleServiceActive(serviceId: string, isActive: boolean): Promise<void> {
  await requireAdmin();
  await db.service.update({
    where: { id: serviceId },
    data: { isActive },
  });
  revalidatePath('/admin/services');
}

export async function createService(formData: FormData): Promise<{ error?: string }> {
  await requireAdmin();
  const name = String(formData.get('name') ?? '').trim();
  const categoryId = String(formData.get('categoryId') ?? '').trim();
  const basePrice = Number(formData.get('basePrice') ?? 0);
  if (!name || !categoryId || !Number.isFinite(basePrice) || basePrice < 0) {
    return { error: 'Valid service name, category, and non-negative price are required.' };
  }
  const slug = name.toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '');
  await db.service.create({
    data: { name, slug, categoryId, basePrice: Math.round(basePrice), isActive: true },
  });
  revalidatePath('/admin/services');
  return {};
}
