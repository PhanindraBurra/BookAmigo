# BookAmigo canonical QA defect register

| ID | Screen | Symptom | Confirmed root cause | Regression protection | Evidence | Status | Checkpoint |
|---|---|---|---|---|---|---|---|
| AUTH-001 | All auth | Excessive top blank area / clipped roof | Root `Scaffold` applied authenticated shell padding to auth screens, then auth applied its own safe-area/scroll handling | `tests/unit/mobile-auth-layout.test.mjs`, shared root viewport gate and runtime captures | `auth-root-cause-initial.png`, `auth-root-cause-scrolled.png` | CLOSED | `cb1a6c7` |
| AUTH-002 | Auth footer | Bottom controls hidden or unreachable | Same duplicated root padding plus artificial auth viewport constraints | `tests/unit/mobile-auth-layout.test.mjs`, single-scroll scaffold and keyboard capture | `auth-keyboard-fixed.png` | CLOSED | `cb1a6c7` |
| AUTH-003 | Role selector | Professional icon unclear | Replaced manual glyph with shared HardHat wearer vector | `tests/unit/mobile-auth-layout.test.mjs`, shared icon runtime capture | `helmeted-professional-runtime.png` | CLOSED | `8d1ab6d` |
| AUTH-004 | Login | Raw technical timeout text | Screen exposed API exception text directly | `tests/unit/mobile-auth-layout.test.mjs`, shared customer-friendly error mapping and validation capture | `auth-validation-error-fixed.png` | CLOSED | `cb1a6c7` |
| AUTH-005 | Mobile OTP verification | Verify button compressed/wrapped; Resend and Change Number crowded in one row; SMS not received during physical-device attempt | OTP stage placed three variable-width controls in one horizontal `Row`; no six-cell logical input or stable full-width action hierarchy | `tests/unit/firebaseOtpFcm.test.mjs`, debug-only fixture isolation assertion, OTP state/layout assertions | `qa/runtime-otp-fixed/otp-entry.png`, `qa/runtime-otp-fixed/otp-verification-fixture-full.png`; error/loading/disabled paths remain assertion-covered | RUNTIME FIXTURE VERIFIED / LIVE SMS PENDING | 38421c2 |

Defects reopen if they reappear in a runtime capture or interaction test.
# Source-review correction tracking

- SEC-016 / P0: Current-account authorization and deleted/suspended session rejection — source corrected; local TypeScript and regression gate verified; hosted/physical runtime pending.
- SEC-017 / P0: Duplicate booking and stale location writes — idempotent serializable booking path and conditional PostgreSQL location upsert added; live concurrent PostgreSQL execution pending owner-controlled SQL test.
- SEC-018 / P1: Raw bank payout details could be reduced to last-four text — bank setup now fails closed until an approved encrypted/provider-reference integration is configured; UPI remains supported.

