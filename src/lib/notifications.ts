import { assertOwnershipOrAdmin, type SessionPayload } from './auth';

export type NotificationPlatform = 'ANDROID' | 'IOS' | 'WEB';

export function assertCanRegisterDeviceToken(params: {
  session: SessionPayload;
  targetUserId: string;
  token: string;
  platform: NotificationPlatform;
}): void {
  assertOwnershipOrAdmin(params.session, params.targetUserId);
  if (!params.token || params.token.trim().length < 10) {
    throw new Error('Invalid FCM device token.');
  }
}
