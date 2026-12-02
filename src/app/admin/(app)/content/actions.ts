'use server';

import { revalidatePath } from 'next/cache';

export async function updateContentBlock(): Promise<{ error?: string }> {
  revalidatePath('/admin/content');
  return {};
}
