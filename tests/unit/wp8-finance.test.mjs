import test from 'node:test';
import assert from 'node:assert/strict';
import crypto from 'node:crypto';

test('WP8: Razorpay signature, webhook, and payment lifecycle', async () => {
  const {
    verifyRazorpayPaymentSignature,
    verifyRazorpayWebhookSignature,
    assertValidPaymentTransition,
    validatePaymentOrderAmount,
  } = await import('../../src/lib/razorpay.ts');

  const secret = 'rzp_test_secret_123456';
  const orderId = 'order_abc123';
  const paymentId = 'pay_xyz789';
  const sig = crypto.createHmac('sha256', secret).update(`${orderId}|${paymentId}`).digest('hex');

  assert.equal(verifyRazorpayPaymentSignature({ orderId, paymentId, signature: sig, secretOverride: secret }), true);
  assert.equal(verifyRazorpayPaymentSignature({ orderId, paymentId, signature: 'tampered', secretOverride: secret }), false);

  const rawBody = '{"event":"payment.captured"}';
  const whSig = crypto.createHmac('sha256', secret).update(rawBody).digest('hex');
  assert.equal(verifyRazorpayWebhookSignature({ rawBody, signature: whSig, webhookSecretOverride: secret }), true);
  assert.equal(verifyRazorpayWebhookSignature({ rawBody, signature: 'bad', webhookSecretOverride: secret }), false);

  assert.doesNotThrow(() => assertValidPaymentTransition('PENDING', 'PAID'));
  assert.throws(() => assertValidPaymentTransition('FAILED', 'PAID'));
  assert.equal(validatePaymentOrderAmount(49900, 'INR'), 49900);
  assert.throws(() => validatePaymentOrderAmount(49900, 'USD'));

  const { selectVerifiedOrLatestPayment } = await import('../../src/lib/razorpay.ts');
  const selected = selectVerifiedOrLatestPayment([
    { id: 'p1', status: 'FAILED', amount: 49900, createdAt: new Date('2026-12-01T10:00:00Z') },
    { id: 'p2', status: 'PAID', amount: 49900, createdAt: new Date('2026-12-01T09:00:00Z') },
  ]);
  assert.equal(selected?.id, 'p2');
});

test('WP8: wallet ledger, coupons, and payouts', async () => {
  const { computeNextWalletBalancePaise, assertWalletAccess } = await import('../../src/lib/wallet.ts');
  const { computeCouponDiscountPaise } = await import('../../src/lib/coupons.ts');
  const {
    computeNetAgentEarningPaise,
    maskPayoutAccount,
    assertValidPayoutTransition,
    assertAdminCanManagePayout,
  } = await import('../../src/lib/payouts.ts');

  assert.equal(computeNextWalletBalancePaise({ currentBalancePaise: 10000, amountPaise: 5000, type: 'CREDIT' }), 15000);
  assert.equal(computeNextWalletBalancePaise({ currentBalancePaise: 10000, amountPaise: 4000, type: 'DEBIT' }), 6000);
  assert.throws(() => computeNextWalletBalancePaise({ currentBalancePaise: 1000, amountPaise: 5000, type: 'DEBIT' }), /Insufficient/);
  assert.throws(() => assertWalletAccess({ sub: 'u2', role: 'CUSTOMER' }, 'u1'), /ownership/);

  const discount = computeCouponDiscountPaise({
    coupon: { code: 'WELCOME20', discount: 20, isPercent: true, maxUses: 100, usedCount: 5, isActive: true, expiresAt: null },
    bookingAmountPaise: 50000,
  });
  assert.equal(discount, 10000);

  assert.throws(() => computeNetAgentEarningPaise({ grossPaise: 50000, commissionPercent: undefined }), /commissionPercent/);
  assert.equal(computeNetAgentEarningPaise({ grossPaise: 50000, commissionPercent: 15 }), 42500);
  assert.equal(maskPayoutAccount('123456789012'), '********9012');
  assert.doesNotThrow(() => assertValidPayoutTransition('PENDING', 'PROCESSING'));
  assert.throws(() => assertValidPayoutTransition('PAID', 'PENDING'));
  assert.throws(() => assertAdminCanManagePayout({ sub: 'c1', role: 'CUSTOMER' }), /Forbidden/);
});
