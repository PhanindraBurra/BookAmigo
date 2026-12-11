export type NotificationCategory = 'BOOKING' | 'CHAT' | 'MARKETING' | 'SECURITY';

const preferenceField: Record<Exclude<NotificationCategory, 'SECURITY'>, 'bookingUpdates' | 'chatMessages' | 'marketing'> = {
  BOOKING: 'bookingUpdates',
  CHAT: 'chatMessages',
  MARKETING: 'marketing',
};

export function isNotificationAllowed(category: NotificationCategory, preference: { bookingUpdates?: boolean; chatMessages?: boolean; marketing?: boolean } | null | undefined): boolean {
  return category === 'SECURITY' || preference?.[preferenceField[category]] !== false;
}
