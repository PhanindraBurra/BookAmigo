import { getPublicEnv, getServerEnv } from './env';

export const ALLOWED_MEDIA_MIME_TYPES = new Set([
  'image/jpeg',
  'image/png',
  'image/webp',
  'application/pdf',
]);

export const MAX_UPLOAD_BYTES = 5 * 1024 * 1024; // 5 MB
export const MAX_SERVICE_IMAGE_BYTES = 2 * 1024 * 1024; // 2 MB

export type StorageBucket = 'verification-docs' | 'profile-photos' | 'service-images';

export class StorageProviderUnavailableError extends Error {
  constructor(message = 'Supabase Storage is not configured.') {
    super(message);
    this.name = 'StorageProviderUnavailableError';
  }
}

function getSupabaseSecretKey(): string | null {
  const srv = getServerEnv();
  return srv.SUPABASE_SECRET_KEY || srv.SUPABASE_SERVICE_ROLE_KEY || null;
}

export function isSupabaseStorageConfigured(): boolean {
  const pub = getPublicEnv();
  return Boolean(pub.NEXT_PUBLIC_SUPABASE_URL && getSupabaseSecretKey());
}

export function validateUploadInput(params: {
  bucket: StorageBucket;
  mimeType: string;
  sizeBytes: number;
}): { ok: true } | { ok: false; error: string } {
  if (!ALLOWED_MEDIA_MIME_TYPES.has(params.mimeType)) {
    return { ok: false, error: 'Unsupported file type.' };
  }
  if (params.bucket !== 'verification-docs' && params.mimeType === 'application/pdf') {
    return { ok: false, error: 'PDF files are only allowed in private verification-docs.' };
  }
  const maxBytes = params.bucket === 'service-images' ? MAX_SERVICE_IMAGE_BYTES : MAX_UPLOAD_BYTES;
  if (params.sizeBytes <= 0 || params.sizeBytes > maxBytes) {
    return {
      ok: false,
      error: `File size must be between 1 byte and ${maxBytes / (1024 * 1024)} MB.`,
    };
  }
  return { ok: true };
}

/**
 * Creates a short-lived signed upload URL via Supabase Storage REST API.
 */
export async function createSignedUploadUrl(params: {
  bucket: StorageBucket;
  objectPath: string;
}): Promise<{ signedUrl: string; path: string }> {
  if (!isSupabaseStorageConfigured()) {
    throw new StorageProviderUnavailableError();
  }
  const baseUrl = getPublicEnv().NEXT_PUBLIC_SUPABASE_URL!;
  const serviceKey = getSupabaseSecretKey()!;

  const res = await fetch(
    `${baseUrl}/storage/v1/object/upload/sign/${params.bucket}/${params.objectPath}`,
    {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${serviceKey}`,
        apikey: serviceKey,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({ expiresIn: 300 }),
    }
  );

  if (!res.ok) {
    throw new Error(`Supabase Storage signed upload failed (${res.status}).`);
  }

  const json = (await res.json()) as { url?: string };
  if (!json.url) {
    throw new Error('Supabase Storage response missing signed url.');
  }

  return {
    signedUrl: `${baseUrl}/storage/v1${json.url}`,
    path: params.objectPath,
  };
}

/**
 * Creates a short-lived signed download URL for private verification documents.
 */
export async function createSignedDownloadUrl(params: {
  bucket: StorageBucket;
  objectPath: string;
}): Promise<{ signedUrl: string; path: string }> {
  if (!isSupabaseStorageConfigured()) {
    throw new StorageProviderUnavailableError();
  }
  const baseUrl = getPublicEnv().NEXT_PUBLIC_SUPABASE_URL!;
  const serviceKey = getSupabaseSecretKey()!;

  const res = await fetch(
    `${baseUrl}/storage/v1/object/sign/${params.bucket}/${params.objectPath}`,
    {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${serviceKey}`,
        apikey: serviceKey,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({ expiresIn: 120 }),
    }
  );

  if (!res.ok) {
    throw new Error(`Supabase Storage signed download failed (${res.status}).`);
  }

  const json = (await res.json()) as { signedURL?: string };
  if (!json.signedURL) {
    throw new Error('Supabase Storage response missing signedURL.');
  }

  return {
    signedUrl: `${baseUrl}/storage/v1${json.signedURL}`,
    path: params.objectPath,
  };
}
