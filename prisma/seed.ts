import dotenv from 'dotenv';
import { db } from '../src/lib/db';
import { hashPassword } from '../src/lib/auth';

dotenv.config({ path: '.env.local' });
dotenv.config();

async function main() {
  if (process.env.NODE_ENV === 'production') {
    throw new Error('Refusing to run development seed in production.');
  }
  if (process.env.ALLOW_DEV_SEED !== 'true') {
    throw new Error('Refusing to run seed: set ALLOW_DEV_SEED=true explicitly.');
  }
  const devRef = process.env.SUPABASE_DEV_PROJECT_REF?.trim();
  const dbUrl = process.env.DATABASE_URL ?? '';
  if (!devRef || !dbUrl.includes(devRef)) {
    throw new Error(
      'Refusing to run seed: SUPABASE_DEV_PROJECT_REF must be set and match DATABASE_URL.'
    );
  }

  const devPassword = process.env.DEV_SEED_PASSWORD ?? 'BookAmigoDev!2026';
  const passwordHash = await hashPassword(devPassword);

  const admin = await db.user.upsert({
    where: { email: 'admin@bookamigo.dev' },
    update: {},
    create: {
      email: 'admin@bookamigo.dev',
      name: 'Dev Admin',
      role: 'ADMIN',
      passwordHash,
    },
  });

  const customer = await db.user.upsert({
    where: { email: 'customer@bookamigo.dev' },
    update: {},
    create: {
      email: 'customer@bookamigo.dev',
      name: 'Dev Customer',
      role: 'CUSTOMER',
      passwordHash,
      customerProfile: { create: { name: 'Dev Customer' } },
    },
  });

  const approvedPro = await db.user.upsert({
    where: { email: 'pro.approved@bookamigo.dev' },
    update: {},
    create: {
      email: 'pro.approved@bookamigo.dev',
      name: 'Dev Approved Pro',
      role: 'AGENT',
      passwordHash,
      agentProfile: {
        create: {
          name: 'Dev Approved Pro',
          status: 'APPROVED',
          verificationStatus: 'APPROVED',
          experienceYears: 4,
          bio: 'Synthetic development fixture professional.',
        },
      },
    },
    include: { agentProfile: true },
  });
  const approvedAgentId = approvedPro.agentProfile!.id;

  await db.user.upsert({
    where: { email: 'pro.pending@bookamigo.dev' },
    update: {},
    create: {
      email: 'pro.pending@bookamigo.dev',
      name: 'Dev Pending Pro',
      role: 'AGENT',
      passwordHash,
      agentProfile: {
        create: {
          name: 'Dev Pending Pro',
          status: 'PENDING',
          verificationStatus: 'PENDING',
          experienceYears: 1,
        },
      },
    },
  });

  await db.user.upsert({
    where: { email: 'suspended@bookamigo.dev' },
    update: {},
    create: {
      email: 'suspended@bookamigo.dev',
      name: 'Dev Suspended User',
      role: 'CUSTOMER',
      isSuspended: true,
      passwordHash,
    },
  });

  const category = await db.serviceCategory.upsert({
    where: { slug: 'home-cleaning' },
    update: {},
    create: {
      name: 'Home Cleaning',
      slug: 'home-cleaning',
      group: 'Home Care',
      isActive: true,
      sortOrder: 1,
    },
  });

  const service = await db.service.upsert({
    where: { slug: 'standard-home-cleaning' },
    update: {},
    create: {
      name: 'Standard Home Cleaning',
      slug: 'standard-home-cleaning',
      categoryId: category.id,
      basePrice: 49900,
      isActive: true,
    },
  });

  await db.agentService.upsert({
    where: { agentId_serviceId: { agentId: approvedAgentId, serviceId: service.id } },
    update: {},
    create: {
      agentId: approvedAgentId,
      serviceId: service.id,
      price: 49900,
      isActive: true,
    },
  });

  const existingAddress = await db.address.findFirst({
    where: { userId: customer.id, label: 'Home' },
  });
  const address =
    existingAddress ??
    (await db.address.create({
      data: {
        userId: customer.id,
        label: 'Home',
        line1: '101 Dev Street, Danavaipeta',
        city: 'Rajahmundry',
        pincode: '533103',
        lat: 17.0005,
        lng: 81.804,
        isDefault: true,
      },
    }));

  const startAt = new Date(Date.now() + 24 * 60 * 60 * 1000);
  const existingAvail = await db.availability.findFirst({
    where: { agentId: approvedAgentId, startTime: '09:00', endTime: '10:00' },
  });
  if (!existingAvail) {
    await db.availability.create({
      data: {
        agentId: approvedAgentId,
        date: startAt,
        startTime: '09:00',
        endTime: '10:00',
        active: true,
      },
    });
  }

  const existingBooking = await db.booking.findFirst({
    where: { customerId: customer.id, agentId: approvedAgentId, serviceId: service.id },
  });
  const booking =
    existingBooking ??
    (await db.booking.create({
      data: {
        customerId: customer.id,
        agentId: approvedAgentId,
        serviceId: service.id,
        addressId: address.id,
        scheduledAt: startAt,
        durationMins: 60,
        hourlyRate: 49900,
        totalAmount: 49900,
        status: 'COMPLETED',
      },
    }));

  const existingPayment = await db.payment.findFirst({
    where: { bookingId: booking.id, provider: 'DEV_FIXTURE' },
  });
  if (!existingPayment) {
    await db.payment.create({
      data: {
        bookingId: booking.id,
        amount: 49900,
        currency: 'INR',
        status: 'PAID',
        method: 'ONLINE',
        provider: 'DEV_FIXTURE',
        providerOrderId: `dev_order_${booking.id.slice(-8)}`,
      },
    });
  }

  await db.auditLog.create({
    data: {
      actorId: admin.id,
      action: 'DEV_SEED_COMPLETED',
      entity: 'System',
      targetType: 'System',
      targetId: 'seed',
      reason: 'Deterministic WP10B development seed',
    },
  });

  console.log('Development seed completed.');
}

main()
  .catch((err) => {
    console.error(err);
    process.exit(1);
  })
  .finally(async () => {
    await db.$disconnect();
  });
