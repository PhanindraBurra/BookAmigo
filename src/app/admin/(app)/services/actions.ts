'use server';

import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';
import { requireAdmin } from '@/lib/auth';

function toSlug(raw: string): string {
  return raw
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-|-$/g, '')
    .slice(0, 80);
}

export async function toggleServiceActive(categoryId: string, _formData?: FormData): Promise<void> {
  await requireAdmin();
  const cat = await db.serviceCategory.findUnique({ where: { id: categoryId }, select: { isActive: true } });
  if (!cat) return;
  await db.serviceCategory.update({
    where: { id: categoryId },
    data: { isActive: !cat.isActive },
  });
  revalidatePath('/admin/services');
  revalidatePath('/admin/dashboard');
}

export async function createCategory(formData: FormData): Promise<void> {
  await requireAdmin();
  const name = String(formData.get('name') ?? '').trim();
  const group = String(formData.get('group') ?? '').trim() || 'Home Repairs';
  const sortOrderRaw = Number(formData.get('sortOrder') ?? 10);
  const sortOrder = Number.isFinite(sortOrderRaw) ? Math.max(0, Math.round(sortOrderRaw)) : 10;
  if (!name) return;
  const slug = toSlug(name);
  if (!slug) return;
  await db.serviceCategory.upsert({
    where: { slug },
    update: { name, group, sortOrder, isActive: true },
    create: { name, slug, group, sortOrder, isActive: true },
  });
  revalidatePath('/admin/services');
  revalidatePath('/admin/dashboard');
}

export async function createService(formData: FormData): Promise<void> {
  await requireAdmin();
  const name = String(formData.get('name') ?? '').trim();
  const categoryId = String(formData.get('categoryId') ?? '').trim();
  const cluster = String(formData.get('cluster') ?? '').trim() || null;
  const description = String(formData.get('description') ?? '').trim() || null;
  const priceRupeesRaw = String(formData.get('basePriceInr') ?? formData.get('basePrice') ?? '').trim();
  const isPricePending = formData.get('isPricePending') === 'on' || priceRupeesRaw === '';
  const priceRupees = priceRupeesRaw === '' ? 0 : Number(priceRupeesRaw);
  if (!name || !categoryId || !Number.isFinite(priceRupees) || priceRupees < 0) return;

  const basePricePaise = isPricePending ? 0 : Math.round(priceRupees * 100);
  const baseSlug = toSlug(`${name}-${Date.now().toString(36).slice(-4)}`);
  const created = await db.service.create({
    data: {
      name,
      slug: baseSlug,
      categoryId,
      description,
      basePrice: basePricePaise,
      isActive: true,
    },
  });
  await db
    .$executeRawUnsafe(
      `UPDATE public."Service" SET "cluster" = $2, "pricingMode" = $3, "isPricePending" = $4 WHERE id = $1`,
      created.id,
      cluster,
      isPricePending ? 'CONSULTATION' : 'FIXED',
      isPricePending,
    )
    .catch(() => undefined);

  revalidatePath('/admin/services');
  revalidatePath('/admin/dashboard');
}

export async function updateServiceItem(serviceId: string, formData: FormData): Promise<void> {
  await requireAdmin();
  const cluster = String(formData.get('cluster') ?? '').trim() || null;
  const priceRupeesRaw = String(formData.get('basePriceInr') ?? '').trim();
  const parsedRupees = priceRupeesRaw === '' ? 0 : Number(priceRupeesRaw);
  if (!Number.isFinite(parsedRupees) || parsedRupees < 0) return;

  const isPricePending = parsedRupees <= 0;
  const basePricePaise = isPricePending ? 0 : Math.round(parsedRupees * 100);

  await db.service.update({
    where: { id: serviceId },
    data: { basePrice: basePricePaise },
  });
  await db
    .$executeRawUnsafe(
      `UPDATE public."Service" SET "cluster" = $2, "pricingMode" = $3, "isPricePending" = $4 WHERE id = $1`,
      serviceId,
      cluster,
      isPricePending ? 'CONSULTATION' : 'FIXED',
      isPricePending,
    )
    .catch(() => undefined);

  revalidatePath('/admin/services');
}

export async function toggleServiceItemActive(serviceId: string, _formData?: FormData): Promise<void> {
  await requireAdmin();
  const svc = await db.service.findUnique({ where: { id: serviceId }, select: { isActive: true } });
  if (!svc) return;
  await db.service.update({
    where: { id: serviceId },
    data: { isActive: !svc.isActive },
  });
  revalidatePath('/admin/services');
}
