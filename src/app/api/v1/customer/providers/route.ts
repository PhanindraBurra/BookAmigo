import { NextRequest } from 'next/server';
import { db } from '@/lib/db';
import { apiOk, parsePagination } from '@/lib/api/v1';

export async function GET(req: NextRequest) {
  const { page, limit, skip } = parsePagination(req);
  const where = {
    status: 'APPROVED' as const,
    verificationStatus: 'APPROVED' as const,
    user: { isSuspended: false },
  };

  const [providers, total] = await Promise.all([
    db.agentProfile.findMany({
      where,
      select: {
        id: true,
        userId: true,
        name: true,
        bio: true,
        experienceYears: true,
        verificationStatus: true,
        services: { include: { service: { select: { id: true, name: true, basePrice: true } } } },
      },
      orderBy: { createdAt: 'desc' },
      skip,
      take: limit,
    }),
    db.agentProfile.count({ where }),
  ]);

  return apiOk({ providers, pagination: { page, limit, total } });
}
