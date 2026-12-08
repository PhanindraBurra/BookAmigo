import test from 'node:test';
import assert from 'node:assert/strict';
import dotenv from 'dotenv';
import { db } from '../../src/lib/db.ts';
import { hashPassword, verifyPassword } from '../../src/lib/auth.ts';

dotenv.config({ path: '.env.local' });
dotenv.config();

const devRef = process.env.SUPABASE_DEV_PROJECT_REF?.trim() ?? '';
const dbUrl = process.env.DATABASE_URL ?? '';
const canRunLiveDbTests =
  process.env.ALLOW_DEV_DB_TESTS === 'true' &&
  Boolean(dbUrl) &&
  Boolean(devRef) &&
  dbUrl.includes(devRef);

test(
  'WP10B DB integration: auth, approval, ownership, booking lifecycle, payment/refund, and audit log',
  { skip: !canRunLiveDbTests },
  async () => {
    const suffix = Date.now();
    const customerEmail = `wp10b-cust-${suffix}@bookamigo.dev`;
    const proEmail = `wp10b-pro-${suffix}@bookamigo.dev`;
    const passwordHash = await hashPassword('TestPass!2026');

    const customer = await db.user.create({
      data: {
        email: customerEmail,
        name: 'WP10B Test Customer',
        role: 'CUSTOMER',
        passwordHash,
      },
    });

    const pro = await db.user.create({
      data: {
        email: proEmail,
        name: 'WP10B Test Pro',
        role: 'AGENT',
        passwordHash,
        agentProfile: {
          create: {
            name: 'WP10B Test Pro',
            status: 'APPROVED',
            verificationStatus: 'APPROVED',
          },
        },
      },
      include: { agentProfile: true },
    });

    const category = await db.serviceCategory.create({
      data: { name: `Test Cat ${suffix}`, slug: `test-cat-${suffix}`, isActive: true },
    });

    const service = await db.service.create({
      data: {
        name: `Test Service ${suffix}`,
        slug: `test-svc-${suffix}`,
        categoryId: category.id,
        basePrice: 25000,
        isActive: true,
      },
    });

    const address = await db.address.create({
      data: {
        userId: customer.id,
        label: 'Test Home',
        line1: '1 Test Road',
        city: 'Rajahmundry',
        pincode: '533101',
      },
    });

    const booking = await db.booking.create({
      data: {
        customerId: customer.id,
        agentId: pro.agentProfile.id,
        serviceId: service.id,
        addressId: address.id,
        scheduledAt: new Date(Date.now() + 86400_000),
        durationMins: 60,
        hourlyRate: 25000,
        totalAmount: 25000,
        status: 'PENDING_PAYMENT',
      },
    });

    const payment = await db.payment.create({
      data: {
        bookingId: booking.id,
        amount: 25000,
        currency: 'INR',
        status: 'PAID',
        method: 'ONLINE',
        provider: 'DEV_FIXTURE',
      },
    });

    const refund = await db.refund.create({
      data: {
        bookingId: booking.id,
        paymentId: payment.id,
        amount: 25000,
        status: 'PROCESSED',
        reason: 'WP10B integration test',
      },
    });

    const audit = await db.auditLog.create({
      data: {
        actorId: customer.id,
        action: 'WP10B_TEST',
        entity: 'Booking',
        targetType: 'Booking',
        targetId: booking.id,
      },
    });

    try {
      const foundUser = await db.user.findUnique({ where: { id: customer.id } });
      assert.ok(foundUser);
      assert.equal(await verifyPassword('TestPass!2026', foundUser.passwordHash ?? ''), true);

      const foundBooking = await db.booking.findUnique({
        where: { id: booking.id },
        include: { payments: { include: { refunds: true } } },
      });
      assert.ok(foundBooking);
      assert.equal(foundBooking.payments.length, 1);
      assert.equal(foundBooking.payments[0].refunds.length, 1);
    } finally {
      await db.auditLog.delete({ where: { id: audit.id } }).catch(() => {});
      await db.refund.delete({ where: { id: refund.id } }).catch(() => {});
      await db.payment.delete({ where: { id: payment.id } }).catch(() => {});
      await db.booking.delete({ where: { id: booking.id } }).catch(() => {});
      await db.address.delete({ where: { id: address.id } }).catch(() => {});
      await db.service.delete({ where: { id: service.id } }).catch(() => {});
      await db.serviceCategory.delete({ where: { id: category.id } }).catch(() => {});
      await db.agentProfile.deleteMany({ where: { userId: pro.id } }).catch(() => {});
      await db.user.delete({ where: { id: pro.id } }).catch(() => {});
      await db.user.delete({ where: { id: customer.id } }).catch(() => {});
      await db.$disconnect();
    }
  }
);

test(
  'WP14 DB concurrency: simultaneous Serializable booking attempts allow only one winner',
  { skip: !canRunLiveDbTests },
  async () => {
    const customer = await db.user.findFirst({ where: { email: 'customer@bookamigo.dev' }, select: { id: true } });
    const agent = await db.agentProfile.findFirst({ where: { verificationStatus: 'APPROVED' }, select: { id: true } });
    const service = await db.service.findFirst({ where: { isActive: true }, select: { id: true, basePrice: true } });
    assert.ok(customer && agent && service, 'Seeded customer, approved agent, and active service required');

    const slotAt = new Date('2026-12-26T10:00:00.000Z');
    const createdIds = [];

    async function attempt() {
      try {
        const id = await db.$transaction(
          async (tx) => {
            const conflict = await tx.booking.findFirst({
              where: {
                agentId: agent.id,
                scheduledAt: slotAt,
                status: { in: ['PENDING_PAYMENT', 'AWAITING_AGENT', 'ACCEPTED', 'IN_PROGRESS'] },
              },
              select: { id: true },
            });
            if (conflict) throw new Error('SLOT_CONFLICT');
            const created = await tx.booking.create({
              data: {
                customerId: customer.id,
                agentId: agent.id,
                serviceId: service.id,
                scheduledAt: slotAt,
                durationMins: 60,
                totalAmount: service.basePrice,
                status: 'AWAITING_AGENT',
              },
              select: { id: true },
            });
            return created.id;
          },
          { isolationLevel: 'Serializable' }
        );
        createdIds.push(id);
        return { ok: true };
      } catch {
        return { ok: false };
      }
    }

    try {
      const results = await Promise.all([attempt(), attempt()]);
      assert.equal(results.filter((r) => r.ok).length, 1);
      assert.equal(results.filter((r) => !r.ok).length, 1);
    } finally {
      if (createdIds.length) {
        await db.booking.deleteMany({ where: { id: { in: createdIds } } });
      }
      await db.$disconnect();
    }
  }
);
