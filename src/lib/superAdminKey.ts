import crypto from 'node:crypto';
import { requireServerSecret } from './env';

export function verifySuperAdminKey(candidate: string | null | undefined): boolean {
  if (!candidate) return false;
  const expected = requireServerSecret('SUPER_ADMIN_KEY');
  const a = Buffer.from(candidate, 'utf8');
  const b = Buffer.from(expected, 'utf8');
  if (a.length !== b.length) return false;
  return crypto.timingSafeEqual(a, b);
}
