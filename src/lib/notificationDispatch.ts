import { db } from '@/lib/db';
import { sendFcmNotification } from '@/lib/firebaseAdmin';
import { isNotificationAllowed, type NotificationCategory } from '@/lib/notificationPolicy';

export async function dispatchUserNotification(input: {
  userId: string;
  category: NotificationCategory;
  title: string;
  body: string;
  data?: Record<string, string>;
}): Promise<{ persisted: boolean; pushed: number; suppressed: boolean }> {
  const preference = await db.notificationPreference.findUnique({ where: { userId: input.userId } });
  const allowed = isNotificationAllowed(input.category, preference);
  if (!allowed) return { persisted: false, pushed: 0, suppressed: true };

  await db.notification.create({ data: { userId: input.userId, title: input.title, body: input.body } });
  const tokens = await db.deviceToken.findMany({ where: { userId: input.userId }, select: { token: true } });
  let pushed = 0;
  for (const token of tokens) {
    const result = await sendFcmNotification({ token: token.token, title: input.title, body: input.body, data: input.data });
    if (result.ok) pushed += 1;
  }
  return { persisted: true, pushed, suppressed: false };
}
