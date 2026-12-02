'use server';

import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';

export async function toggleServiceActive(serviceId: string, isActive: boolean): Promise<void> {
  await db.service.update({
    where: { id: serviceId },
    data: { isActive },
  });
  revalidatePath('/admin/services');
}

export async function createService(formData: FormData): Promise<{ error?: string }> {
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
