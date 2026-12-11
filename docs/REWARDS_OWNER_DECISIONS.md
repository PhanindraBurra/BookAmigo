# BookAmigo Rewards — Owner Decisions Required

Status: policy-gated; no reward balance or redemption is enabled.

The current wallet ledger and coupon models support monetary transactions and promotional coupons, but do not define a separate rewards ledger or approved earning policy. The following decisions are required before implementation can issue or redeem rewards.

## Decisions

1. **Earning trigger**
   - Which events earn rewards: completed booking, successful referral, review submission, first booking, or another approved event?
   - Are cancelled, refunded, disputed, or chargeback bookings excluded?

2. **Calculation**
   - Fixed points/credits per event, percentage of eligible booking value, or tiered rules?
   - What is the INR value of one point/credit, if it has monetary value?
   - Are taxes, discounts, wallet credits and service fees included in the eligible amount?

3. **Redemption**
   - Can rewards become wallet credit, coupon discount, or both?
   - Minimum balance, maximum redemption per booking, and eligible service/category restrictions?
   - Can rewards be combined with coupons or wallet credit?

4. **Expiry and reversals**
   - Expiry duration and timezone (business timezone is Asia/Kolkata).
   - FIFO/LIFO order for expiring credits.
   - Exact reversal behavior after cancellation, refund, dispute, or booking adjustment.

5. **Administration**
   - Which administrator roles can configure rules or make manual adjustments?
   - Must every adjustment include a reason and audit record?
   - Are promotional campaigns required, or is one global policy sufficient for launch?

## Safe implementation boundary

Until these decisions are approved, the mobile and Admin Web products must show no fabricated reward balance, earning rate, expiry, or redemption control. Existing coupons and wallet balances remain governed by their current contracts. After approval, implement an append-only reward ledger, server-side eligibility calculation, idempotent earning/reversal operations, role-restricted administration, and Android/iOS shared read models before enabling redemption.
