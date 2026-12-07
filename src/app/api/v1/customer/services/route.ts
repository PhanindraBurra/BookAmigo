import { NextRequest } from 'next/server';
import { db } from '@/lib/db';
import { apiOk, parsePagination } from '@/lib/api/v1';

export async function GET(req: NextRequest) {
  const { page, limit, skip } = parsePagination(req);
  const url = new URL(req.url);
  const categoryId = url.searchParams.get('categoryId');

  const where = {
    isActive: true,
    ...(categoryId ? { categoryId } : {}),
  };

  const [services, total] = await Promise.all([
    db.service.findMany({
      where,
      include: { category: { select: { id: true, name: true, slug: true } } },
      orderBy: { name: 'asc' },
      skip,
      take: limit,
    }),
    db.service.count({ where }),
  ]);

  return apiOk({ services, pagination: { page, limit, total } });
}
