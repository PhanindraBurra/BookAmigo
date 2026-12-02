'use server';

import { revalidatePath } from 'next/cache';

export async function toggleFavorite(providerId: string): Promise<{ error?: string }> {
  revalidatePath(`/customer/providers/${providerId}`);
  return {};
}
