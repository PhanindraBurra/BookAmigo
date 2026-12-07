import { db } from '@/lib/db';
import { apiOk } from '@/lib/api/v1';

export async function GET() {
  const categories = await db.serviceCategory.findMany({
    where: { isActive: true },
    orderBy: [{ sortOrder: 'asc' }, { name: 'asc' }],
    include: { _count: { select: { services: true } } },
  });
  return apiOk({ categories });
}
