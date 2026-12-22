import { NextRequest } from 'next/server';
import { z } from 'zod';
import { apiError, apiOk, parseJsonBody, requireApiAuth } from '@/lib/api/v1';
import { buildAgentOnboardingState, ONBOARDING_RADIUS_OPTIONS_KM } from '@/lib/agentOnboarding';
import { CURRENT_PRIVACY_VERSION, CURRENT_TERMS_VERSION } from '@/lib/legalDocuments';
import { db } from '@/lib/db';

const putServicesSchema = z.object({
  coverageRadiusKm: z.number().int().min(1).max(200),
  hourlyRateInr: z.number().int().min(1).max(100000),
  items: z
    .array(
      z.object({
        serviceId: z.string().trim().min(1),
        rateInr: z.number().int().min(1).max(100000).optional(),
        isActive: z.boolean().optional(),
      })
    )
    .min(1),
});

async function buildServicesPayload(userId: string) {
  const [user, categories] = await Promise.all([
    db.user.findUnique({
      where: { id: userId },
      include: {
        agentProfile: {
          include: {
            services: {
              include: { service: true },
            },
          },
        },
        legalAcceptances: {
          where: {
            termsVersion: CURRENT_TERMS_VERSION,
            privacyVersion: CURRENT_PRIVACY_VERSION,
          },
          take: 1,
        },
      },
    }),
    db.serviceCategory.findMany({
      where: { isActive: true },
      orderBy: [{ sortOrder: 'asc' }, { name: 'asc' }],
      include: {
        services: {
          where: { isActive: true },
          orderBy: { name: 'asc' },
          select: {
            id: true,
            categoryId: true,
            name: true,
            slug: true,
            description: true,
            basePrice: true,
            isActive: true,
          },
        },
      },
    }),
  ]);

  const prof = user?.agentProfile;
  if (!user || !prof) return null;

  const legalRow = user.legalAcceptances[0] ?? null;
  const onboarding = buildAgentOnboardingState({
    userId: user.id,
    agentId: prof.id,
    mobileVerified: Boolean(user.firebaseUid && user.phone),
    fullName: prof.name ?? user.name,
    profilePhotoPath: prof.profilePhotoPath,
    bio: prof.bio,
    experienceYears: prof.experienceYears,
    experienceLabel: prof.experienceLabel,
    languages: prof.languages,
    legalAccepted: Boolean(legalRow),
    acceptedTermsVersion: legalRow?.termsVersion ?? null,
    acceptedPrivacyVersion: legalRow?.privacyVersion ?? null,
    acceptedAt: legalRow?.acceptedAt?.toISOString() ?? null,
    activeServicesCount: prof.services.length,
    coverageRadius: prof.coverageRadius,
    hourlyRateInr: prof.hourlyRateInr,
    verificationStatus: prof.verificationStatus,
  });

  return {
    categories,
    selectedServices: prof.services.map((row) => ({
      id: row.id,
      serviceId: row.serviceId,
      categoryId: row.service.categoryId,
      serviceName: row.service.name,
      pricePaise: row.price,
      rateInr: Math.max(1, Math.round(row.price / 100)),
      isActive: row.isActive,
    })),
    configuration: {
      coverageRadiusKm: prof.coverageRadius,
      hourlyRateInr: prof.hourlyRateInr,
      verificationStatus: prof.verificationStatus,
      isBookableByCustomers: prof.verificationStatus === 'APPROVED',
      radiusOptionsKm: [...ONBOARDING_RADIUS_OPTIONS_KM],
      minRadiusKm: 1,
      maxRadiusKm: 200,
    },
    onboarding,
  };
}

export async function GET(req: NextRequest) {
  const auth = await requireApiAuth(req, ['AGENT']);
  if (!auth.ok) return auth.response;

  const payload = await buildServicesPayload(auth.session.userId);
  if (!payload) {
    return apiError('NOT_FOUND', 'Professional profile not found.', 404);
  }
  return apiOk(payload);
}

export async function PUT(req: NextRequest) {
  const auth = await requireApiAuth(req, ['AGENT']);
  if (!auth.ok) return auth.response;

  const body = await parseJsonBody(req, putServicesSchema);
  if (!body.ok) return body.response;

  const profile = await db.agentProfile.findUnique({
    where: { userId: auth.session.userId },
    select: { id: true },
  });
  if (!profile) {
    return apiError('NOT_FOUND', 'Professional profile not found.', 404);
  }

  const seen = new Set<string>();
  const serviceIds: string[] = [];
  for (const item of body.data.items) {
    if (seen.has(item.serviceId)) {
      return apiError('VALIDATION_ERROR', 'Duplicate service selections are not allowed.', 400);
    }
    seen.add(item.serviceId);
    serviceIds.push(item.serviceId);
  }

  const validServices = await db.service.findMany({
    where: {
      id: { in: serviceIds },
      isActive: true,
      category: { isActive: true },
    },
    select: { id: true },
  });
  if (validServices.length !== serviceIds.length) {
    return apiError('VALIDATION_ERROR', 'One or more selected services are inactive or invalid.', 400);
  }

  await db.$transaction(async (tx) => {
    await tx.agentProfile.update({
      where: { id: profile.id },
      data: {
        coverageRadius: body.data.coverageRadiusKm,
        hourlyRateInr: body.data.hourlyRateInr,
      },
    });
    await tx.agentService.deleteMany({
      where: {
        agentId: profile.id,
        serviceId: { notIn: serviceIds },
      },
    });
    for (const item of body.data.items) {
      const rateInr = item.rateInr ?? body.data.hourlyRateInr;
      await tx.agentService.upsert({
        where: { agentId_serviceId: { agentId: profile.id, serviceId: item.serviceId } },
        update: { price: rateInr * 100, isActive: item.isActive ?? true },
        create: {
          agentId: profile.id,
          serviceId: item.serviceId,
          price: rateInr * 100,
          isActive: item.isActive ?? true,
        },
      });
    }
    await tx.auditLog.create({
      data: {
        actorId: auth.session.userId,
        action: 'AGENT_SERVICES_CONFIGURED',
        entity: 'AgentProfile',
        targetType: 'AgentProfile',
        targetId: profile.id,
        metadata: {
          coverageRadiusKm: body.data.coverageRadiusKm,
          hourlyRateInr: body.data.hourlyRateInr,
          serviceCount: body.data.items.length,
        },
      },
    });
  });

  const payload = await buildServicesPayload(auth.session.userId);
  return apiOk(payload);
}

export async function POST(req: NextRequest) {
  const auth = await requireApiAuth(req, ['AGENT']);
  if (!auth.ok) return auth.response;

  const singleSchema = z.object({
    serviceId: z.string().min(1),
    price: z.number().int().positive(),
  });
  const body = await parseJsonBody(req, singleSchema);
  if (!body.ok) return body.response;

  const profile = await db.agentProfile.findUnique({
    where: { userId: auth.session.userId },
    select: { id: true },
  });
  if (!profile) {
    return apiError('NOT_FOUND', 'Professional profile not found.', 404);
  }

  const svc = await db.service.findUnique({
    where: { id: body.data.serviceId },
    include: { category: { select: { isActive: true } } },
  });
  if (!svc || !svc.isActive || !svc.category.isActive) {
    return apiError('NOT_FOUND', 'Service not found or inactive.', 404);
  }

  const offering = await db.agentService.upsert({
    where: { agentId_serviceId: { agentId: profile.id, serviceId: svc.id } },
    update: { price: body.data.price, isActive: true },
    create: {
      agentId: profile.id,
      serviceId: svc.id,
      price: body.data.price,
      isActive: true,
    },
  });
  return apiOk({ offering }, 201);
}
