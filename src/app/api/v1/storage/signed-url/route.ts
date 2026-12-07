import { NextRequest } from 'next/server';
import { z } from 'zod';
import { apiError, apiOk, parseJsonBody, requireApiAuth } from '@/lib/api/v1';
import {
  createSignedDownloadUrl,
  createSignedUploadUrl,
  StorageProviderUnavailableError,
  validateUploadInput,
} from '@/lib/supabaseStorage';

const signedUrlSchema = z.object({
  bucket: z.enum(['verification-docs', 'profile-photos', 'service-images']),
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

  if (bucket === 'service-images' && auth.session.role !== 'ADMIN') {
    return apiError(
      'FORBIDDEN',
      'Only administrators can upload service catalog images.',
      403
    );
  }

  const validation = validateUploadInput({ bucket, mimeType, sizeBytes });
  if (!validation.ok) {
    return apiError('VALIDATION_ERROR', validation.error, 400);
  }

  const folder = bucket === 'service-images' ? 'catalog' : auth.session.userId;
  const objectPath = `${folder}/${Date.now()}-${fileName}`;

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

export async function GET(req: NextRequest) {
  const auth = await requireApiAuth(req);
  if (!auth.ok) return auth.response;

  const bucket = req.nextUrl.searchParams.get('bucket');
  const objectPath = req.nextUrl.searchParams.get('path');

  if (
    (bucket !== 'verification-docs' &&
      bucket !== 'profile-photos' &&
      bucket !== 'service-images') ||
    !objectPath ||
    objectPath.includes('..')
  ) {
    return apiError('VALIDATION_ERROR', 'Invalid bucket or object path.', 400);
  }

  const isOwner = objectPath.startsWith(`${auth.session.userId}/`);
  if (
    (bucket === 'verification-docs' || bucket === 'profile-photos') &&
    !isOwner &&
    auth.session.role !== 'ADMIN'
  ) {
    return apiError(
      'FORBIDDEN',
      'You do not have permission to access this private file.',
      403
    );
  }

  try {
    const signed = await createSignedDownloadUrl({ bucket, objectPath });
    return apiOk(signed);
  } catch (err) {
    if (err instanceof StorageProviderUnavailableError) {
      return apiError('PROVIDER_UNAVAILABLE', err.message, 503);
    }
    return apiError('INTERNAL_ERROR', 'Failed to generate signed download URL.', 500);
  }
}
