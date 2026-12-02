'use server';

import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';
import { requireAdmin } from '@/lib/auth';

export async function createBanner(formData: FormData): Promise<{ error?: string }> {
  await requireAdmin();
  const title = String(formData.get('title') ?? '').trim();
  const imageUrl = String(formData.get('imageUrl') ?? '').trim() || null;
  if (!title) return { error: 'Banner title is required.' };
  await db.banner.create({ data: { title, imageUrl, isActive: true } });
  revalidatePath('/admin/content');
  return {};
}

export async function toggleBanner(id: string, isActive: boolean): Promise<void> {
  await requireAdmin();
  await db.banner.update({ where: { id }, data: { isActive } });
  revalidatePath('/admin/content');
}

export async function deleteBanner(id: string): Promise<void> {
  await requireAdmin();
  await db.banner.delete({ where: { id } });
  revalidatePath('/admin/content');
}

export async function createTestimonial(formData: FormData): Promise<{ error?: string }> {
  await requireAdmin();
  const author = String(formData.get('author') ?? '').trim();
  const quote = String(formData.get('quote') ?? '').trim();
  const rating = Number(formData.get('rating') ?? 5);
  if (!author || !quote) return { error: 'Author and quote are required.' };
  await db.testimonial.create({
    data: { author, quote, rating: Math.min(5, Math.max(1, Math.round(rating))), isActive: true },
  });
  revalidatePath('/admin/content');
  return {};
}

export async function toggleTestimonial(id: string, isActive: boolean): Promise<void> {
  await requireAdmin();
  await db.testimonial.update({ where: { id }, data: { isActive } });
  revalidatePath('/admin/content');
}

export async function deleteTestimonial(id: string): Promise<void> {
  await requireAdmin();
  await db.testimonial.delete({ where: { id } });
  revalidatePath('/admin/content');
}

export async function createFaq(formData: FormData): Promise<{ error?: string }> {
  await requireAdmin();
  const question = String(formData.get('question') ?? '').trim();
  const answer = String(formData.get('answer') ?? '').trim();
  if (!question || !answer) return { error: 'Question and answer are required.' };
  await db.faq.create({ data: { question, answer, isActive: true } });
  revalidatePath('/admin/content');
  return {};
}

export async function toggleFaq(id: string, isActive: boolean): Promise<void> {
  await requireAdmin();
  await db.faq.update({ where: { id }, data: { isActive } });
  revalidatePath('/admin/content');
}

export async function deleteFaq(id: string): Promise<void> {
  await requireAdmin();
  await db.faq.delete({ where: { id } });
  revalidatePath('/admin/content');
}
