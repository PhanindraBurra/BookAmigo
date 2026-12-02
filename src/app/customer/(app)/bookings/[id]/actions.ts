'use server';

import { revalidatePath } from 'next/cache';
import { db } from '@/lib/db';
import { requireAuthenticatedUser, assertOwnershipOrAdmin } from '@/lib/auth';

export async function cancelBooking(bookingId: string): Promise<{ error?: string }> {
  const session = await requireAuthenticatedUser();
  const booking = await db.booking.findUnique({ where: { id: bookingId } });
  if (!booking) return { error: 'Booking not found.' };
  assertOwnershipOrAdmin(session, booking.customerId);
  await db.booking.update({ where: { id: bookingId }, data: { status: 'CANCELLED' } });
  revalidatePath(`/customer/bookings/${bookingId}`);
  return {};
}

export async function getLiveTracking(_bookingId: string): Promise<{
  lat: number | null;
  lng: number | null;
}> {
  return { lat: null, lng: null };
}

export async function isBookingPaid(bookingId: string): Promise<boolean> {
  const payment = await db.payment.findFirst({
    where: { bookingId, status: 'PAID' },
  });
  return Boolean(payment);
}

export async function startPayment(_bookingId: string): Promise<{
  orderId?: string;
  error?: string;
}> {
  return { error: 'Razorpay credentials are not configured.' };
}

export async function confirmPayment(_params: {
  bookingId: string;
  orderId: string;
  paymentId: string;
  signature: string;
}): Promise<{ error?: string }> {
  return { error: 'Payment verification requires Razorpay server configuration.' };
}

export async function reportCheckoutProblem(_bookingId: string, _reason: string): Promise<void> {
  // Audit hook placeholder
}

export async function submitReview(
  bookingId: string,
  userId: string,
  rating: number,
  comment?: string
): Promise<{ error?: string }> {
  await db.review.create({
    data: { bookingId, userId, rating, comment },
  });
  revalidatePath(`/customer/bookings/${bookingId}`);
  return {};
}
