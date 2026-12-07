import { NextRequest } from 'next/server';
import { z } from 'zod';
import { apiError, apiOk, parseJsonBody, requireApiAuth } from '@/lib/api/v1';
import {
  createSignedUploadUrl,
  StorageProviderUnavailableError,
  validateUploadInput,
} from '@/lib/supabaseStorage';

const signedUrlSchema = z.object({
  bucket: z.enum(['public-media', 'verification-docs']),
  fileName: z.string().min(1).max(128).regex(/^[a-zA-Z0-9._-]+$/),
  mimeType: z.string().min(3).max(64),
  sizeBytes: z.number().int().positive(),
});

export async function POST(req: NextRequest) {
  const auth = await requireApiAuth(req);
  if (!auth.ok) return auth.response;

  const body = await parseJsonBody(req, signedUrlSchema);
  if (!body.ok) return body.response;

  const { bucket, fileName, mimeType, sizeBytes } = body.data;

  if (bucket === 'verification-docs' && auth.session.role !== 'AGENT') {
    return apiError(
      'FORBIDDEN',
      'Only professionals can upload verification documents.',
      403
    );
  }

  const validation = validateUploadInput({ bucket, mimeType, sizeBytes });
  if (!validation.ok) {
    return apiError('VALIDATION_ERROR', validation.error, 400);
  }

  const objectPath = `${auth.session.userId}/${Date.now()}-${fileName}`;

  try {
    const signed = await createSignedUploadUrl({ bucket, objectPath });
    return apiOk(signed);
  } catch (err) {
    if (err instanceof StorageProviderUnavailableError) {
      return apiError('PROVIDER_UNAVAILABLE', err.message, 503);
    }
    return apiError('INTERNAL_ERROR', 'Failed to generate signed upload URL.', 500);
  }
}
