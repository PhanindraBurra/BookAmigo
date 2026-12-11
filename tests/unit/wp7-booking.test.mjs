import test from 'node:test';
import assert from 'node:assert/strict';

test('WP7: weeklyHours, agentSchedule, and slot generation', async () => {
  const { validateWeeklyHourEntry, validateScheduleBreaks } = await import('../../src/lib/weeklyHours.ts');
  const { intervalsOverlap } = await import('../../src/lib/agentSchedule.ts');
  const { generateAvailableSlots } = await import('../../src/lib/slots.ts');

  assert.doesNotThrow(() =>
    validateWeeklyHourEntry({ dayOfWeek: 1, startTime: '09:00', endTime: '18:00', isClosed: false })
  );
  assert.throws(() =>
    validateWeeklyHourEntry({ dayOfWeek: 1, startTime: '18:00', endTime: '09:00', isClosed: false })
  );
  assert.deepEqual(validateScheduleBreaks(
    { dayOfWeek: 1, startTime: '09:00', endTime: '18:00', isClosed: false },
    [{ startTime: '12:00', endTime: '13:00' }, { startTime: '15:00', endTime: '15:30' }],
  ), [{ startTime: '12:00', endTime: '13:00' }, { startTime: '15:00', endTime: '15:30' }]);
  assert.throws(() => validateScheduleBreaks(
    { dayOfWeek: 1, startTime: '09:00', endTime: '18:00', isClosed: false },
    [{ startTime: '12:00', endTime: '13:00' }, { startTime: '12:30', endTime: '14:00' }],
  ), /overlap/);

  const a = { start: new Date('2026-12-03T10:00:00+05:30'), end: new Date('2026-12-03T11:00:00+05:30') };
  const b = { start: new Date('2026-12-03T10:30:00+05:30'), end: new Date('2026-12-03T11:30:00+05:30') };
  assert.equal(intervalsOverlap(a, b), true);

  const slots = generateAvailableSlots({
    windowStart: new Date('2026-12-03T09:00:00+05:30'),
    windowEnd: new Date('2026-12-03T12:00:00+05:30'),
    slotDurationMinutes: 60,
    blockedIntervals: [a],
    now: new Date('2026-12-03T08:00:00+05:30'),
  });
  assert.equal(slots.length, 2); // 09:00-10:00 and 11:00-12:00
  assert.throws(() =>
    generateAvailableSlots({
      windowStart: new Date('2026-12-03T09:00:00+05:30'),
      windowEnd: new Date('2026-12-03T12:00:00+05:30'),
      slotDurationMinutes: undefined,
      blockedIntervals: [],
    })
  );
});

test('WP7: quotation, booking lifecycle transitions, and RBAC', async () => {
  const {
    computeAuthoritativeQuotePaise,
    assertValidBookingTransition,
    assertBookingCancelAuthorized,
    assertAgentCanStartOrCompleteJob,
  } = await import('../../src/lib/services/booking.service.ts');

  assert.equal(computeAuthoritativeQuotePaise({ serviceBasePricePaise: 49900 }), 49900);
  assert.throws(() =>
    computeAuthoritativeQuotePaise({ serviceBasePricePaise: 49900, clientSubmittedPaise: 100 })
  );

  assert.doesNotThrow(() => assertValidBookingTransition('PENDING', 'CONFIRMED'));
  assert.throws(() => assertValidBookingTransition('COMPLETED', 'PENDING'));

  assert.throws(() =>
    assertBookingCancelAuthorized({ sub: 'c2', role: 'CUSTOMER' }, 'c1', 'PENDING')
  );
  assert.doesNotThrow(() =>
    assertBookingCancelAuthorized({ sub: 'c1', role: 'CUSTOMER' }, 'c1', 'PENDING')
  );

  assert.throws(() =>
    assertAgentCanStartOrCompleteJob(
      { sub: 'p1', role: 'AGENT', agentStatus: 'PENDING' },
      'p1',
      'ASSIGNED',
      'IN_PROGRESS'
    )
  );
  assert.doesNotThrow(() =>
    assertAgentCanStartOrCompleteJob(
      { sub: 'p1', role: 'AGENT', agentStatus: 'APPROVED' },
      'p1',
      'ASSIGNED',
      'IN_PROGRESS'
    )
  );
});
