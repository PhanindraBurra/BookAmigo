'use server';

import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';
import { requireAdmin } from '@/lib/auth';
import type { ActionResult } from '@/lib/actionResult';

export async function toggleServiceActive(serviceId: string, _formData?: FormData): Promise<void> {
  await requireAdmin();
  const cat = await db.serviceCategory.findUnique({ where: { id: serviceId }, select: { isActive: true } });
  if (!cat) return;
  await db.serviceCategory.update({
    where: { id: serviceId },
    data: { isActive: !cat.isActive },
  });
  revalidatePath('/admin/services');
}

export async function createService(formData: FormData): Promise<void> {
  await requireAdmin();
  const name = String(formData.get('name') ?? '').trim();
  const categoryId = String(formData.get('categoryId') ?? '').trim();
  const basePrice = Number(formData.get('basePrice') ?? 0);
  if (!name || !categoryId || !Number.isFinite(basePrice) || basePrice < 0) {
    return;
  }
  const slug = name.toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '');
  await db.service.create({
    data: { name, slug, categoryId, basePrice: Math.round(basePrice), isActive: true },
  });
  revalidatePath('/admin/services');
}
