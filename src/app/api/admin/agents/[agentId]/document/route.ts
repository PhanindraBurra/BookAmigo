import { NextRequest, NextResponse } from 'next/server';
import { db } from '@/lib/db';
import { requireAdmin } from '@/lib/auth';

export async function GET(
  req: NextRequest,
  context: { params: Promise<{ agentId: string }> },
) {
  try {
    await requireAdmin();
  } catch {
    return NextResponse.json({ ok: false, error: 'Unauthorized' }, { status: 401 });
  }

  const { agentId } = await context.params;
  const rawKind = req.nextUrl.searchParams.get('kind');
  const kind = rawKind === 'photo' ? 'photo' : rawKind === 'bioAudio' ? 'bioAudio' : 'doc';

  if (!agentId || agentId.length > 128) {
    return NextResponse.json({ ok: false, error: 'Invalid agent ID' }, { status: 400 });
  }

  const rows = await db
    .$queryRawUnsafe<Array<{ profilePhotoPath: string | null; verificationDocPath: string | null; bioAudioPath: string | null }>>(
      `SELECT "profilePhotoPath", "verificationDocPath", "bioAudioPath" FROM public."AgentProfile" WHERE id = $1 LIMIT 1`,
      agentId,
    )
    .catch(async () => {
      const prof = await db.agentProfile.findUnique({
        where: { id: agentId },
        select: { profilePhotoPath: true },
      });
      return prof ? [{ profilePhotoPath: prof.profilePhotoPath, verificationDocPath: null, bioAudioPath: null }] : [];
    });

  const row = rows[0];
  if (!row) {
    return NextResponse.json({ ok: false, error: 'Agent not found' }, { status: 404 });
  }

  const bucket =
    kind === 'photo' ? 'profile-photos' : kind === 'bioAudio' ? 'agent-voice-bios' : 'verification-docs';
  const objectPath = (
    kind === 'photo'
      ? row.profilePhotoPath
      : kind === 'bioAudio'
        ? row.bioAudioPath
        : row.verificationDocPath
  )?.trim() ?? '';

  if (!objectPath || objectPath.includes('..')) {
    return NextResponse.json(
      {
        ok: false,
        error:
          kind === 'photo'
            ? 'No profile photo uploaded.'
            : kind === 'bioAudio'
              ? 'No voice bio uploaded.'
              : 'No verification document uploaded.',
      },
      { status: 404 },
    );
  }

  const supabaseUrl = process.env.NEXT_PUBLIC_SUPABASE_URL?.replace(/\/$/, '');
  const serviceKey = process.env.SUPABASE_SERVICE_ROLE_KEY;
  if (!supabaseUrl || !serviceKey) {
    return NextResponse.json(
      { ok: false, error: 'Supabase storage environment is not configured.' },
      { status: 503 },
    );
  }

  const encodedPath = objectPath
    .split('/')
    .map((part) => encodeURIComponent(part))
    .join('/');

  const signRes = await fetch(`${supabaseUrl}/storage/v1/object/sign/${bucket}/${encodedPath}`, {
    method: 'POST',
    headers: {
      Authorization: `Bearer ${serviceKey}`,
      apikey: serviceKey,
      'content-type': 'application/json',
    },
    body: JSON.stringify({ expiresIn: 120 }),
  });

  if (!signRes.ok) {
    return NextResponse.json(
      { ok: false, error: 'Unable to sign storage URL for this file.' },
      { status: 404 },
    );
  }

  const payload = (await signRes.json()) as { signedURL?: string; signedUrl?: string };
  const rawSigned = payload.signedURL ?? payload.signedUrl ?? '';
  if (!rawSigned) {
    return NextResponse.json({ ok: false, error: 'Signed URL was empty.' }, { status: 502 });
  }

  const fullUrl = rawSigned.startsWith('http')
    ? rawSigned
    : `${supabaseUrl}/storage/v1${rawSigned.startsWith('/') ? '' : '/'}${rawSigned}`;

  return NextResponse.redirect(fullUrl, 302);
}
