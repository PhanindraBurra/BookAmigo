import test from 'node:test';
import assert from 'node:assert/strict';

test('WP5: address, customerLocation, and professional RBAC', async () => {
  const { validateAddressInput } = await import('../../src/lib/address.ts');
  const { validateCustomerLocation } = await import('../../src/lib/customerLocation.ts');
  const { canSwitchToAgentMode, assertValidAgentTransition, assertAdminCanReviewAgent } = await import('../../src/lib/agents.ts');

  const addr = validateAddressInput({
    label: 'Home',
    line1: '12-3-4 Danavaipeta',
    city: 'Rajahmundry',
    pincode: '533103',
    lat: 17.0005,
    lng: 81.804,
  });
  assert.equal(addr.pincode, '533103');
  assert.throws(() => validateAddressInput({ label: 'Home', line1: 'Addr', city: 'RJY', pincode: '123' }));

  assert.throws(() => validateCustomerLocation({ city: 'Rajahmundry', lat: 200, lng: 81 }));

  assert.equal(canSwitchToAgentMode({ sub: 'p1', role: 'AGENT', agentStatus: 'APPROVED' }), true);
  assert.equal(canSwitchToAgentMode({ sub: 'p2', role: 'AGENT', agentStatus: 'PENDING' }), false);
  assert.equal(canSwitchToAgentMode({ sub: 'c1', role: 'CUSTOMER' }), false);

  assert.doesNotThrow(() => assertValidAgentTransition('PENDING', 'APPROVED'));
  assert.throws(() => assertValidAgentTransition('APPROVED', 'PENDING'));
  assert.throws(() => assertAdminCanReviewAgent({ sub: 'c1', role: 'CUSTOMER' }), /Forbidden/);
});

test('WP6: pricing validation and category archival', async () => {
  const { validateServiceBasePrice, isCategoryArchivable } = await import('../../src/lib/pricing.ts');
  const { formatStartingRate } = await import('../../src/lib/startingRates.ts');

  assert.equal(validateServiceBasePrice({ basePricePaise: 29900, adminSession: { sub: 'a1', role: 'ADMIN' } }), 29900);
  assert.throws(() => validateServiceBasePrice({ basePricePaise: 29900, adminSession: { sub: 'c1', role: 'CUSTOMER' } }), /Forbidden/);
  assert.throws(() => validateServiceBasePrice({ basePricePaise: -100, adminSession: { sub: 'a1', role: 'ADMIN' } }));

  assert.deepEqual(isCategoryArchivable(true), { canDelete: false, recommendedAction: 'DEACTIVATE' });
  assert.match(formatStartingRate(29900), /299/);
});
