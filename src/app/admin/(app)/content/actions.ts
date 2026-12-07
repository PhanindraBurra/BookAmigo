'use server';

import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';
import { requireAdmin } from '@/lib/auth';

export async function createBanner(formData: FormData): Promise<void> {
  await requireAdmin();
  const title = String(formData.get('title') ?? '').trim();
  const imageUrl = String(formData.get('imageUrl') ?? '').trim() || null;
  if (!title) return;
  await db.banner.create({ data: { title, imageUrl, isActive: true } });
  revalidatePath('/admin/content');
}

export async function toggleBanner(id: string, _formData?: FormData): Promise<void> {
  await requireAdmin();
  const item = await db.banner.findUnique({ where: { id }, select: { isActive: true } });
  if (!item) return;
  await db.banner.update({ where: { id }, data: { isActive: !item.isActive } });
  revalidatePath('/admin/content');
}

export async function deleteBanner(id: string): Promise<void> {
  await requireAdmin();
  await db.banner.delete({ where: { id } });
  revalidatePath('/admin/content');
}

export async function createTestimonial(formData: FormData): Promise<void> {
  await requireAdmin();
  const author = String(formData.get('author') ?? '').trim();
  const quote = String(formData.get('quote') ?? '').trim();
  const rating = Number(formData.get('rating') ?? 5);
  if (!author || !quote) return;
  await db.testimonial.create({
    data: { author, quote, rating: Math.min(5, Math.max(1, Math.round(rating))), isActive: true },
  });
  revalidatePath('/admin/content');
}

export async function toggleTestimonial(id: string, _formData?: FormData): Promise<void> {
  await requireAdmin();
  const item = await db.testimonial.findUnique({ where: { id }, select: { isActive: true } });
  if (!item) return;
  await db.testimonial.update({ where: { id }, data: { isActive: !item.isActive } });
  revalidatePath('/admin/content');
}

export async function deleteTestimonial(id: string): Promise<void> {
  await requireAdmin();
  await db.testimonial.delete({ where: { id } });
  revalidatePath('/admin/content');
}

export async function createFaq(formData: FormData): Promise<void> {
  await requireAdmin();
  const question = String(formData.get('question') ?? '').trim();
  const answer = String(formData.get('answer') ?? '').trim();
  if (!question || !answer) return;
  await db.faq.create({ data: { question, answer, isActive: true } });
  revalidatePath('/admin/content');
}

export async function toggleFaq(id: string, _formData?: FormData): Promise<void> {
  await requireAdmin();
  const item = await db.faq.findUnique({ where: { id }, select: { isActive: true } });
  if (!item) return;
  await db.faq.update({ where: { id }, data: { isActive: !item.isActive } });
  revalidatePath('/admin/content');
}

export async function deleteFaq(id: string): Promise<void> {
  await requireAdmin();
  await db.faq.delete({ where: { id } });
  revalidatePath('/admin/content');
}
