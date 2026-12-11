# Progress ledger

## Active release queue — updated 2026-12-11

| Workstream | Status | Evidence / next action |
|---|---|---|
| Authentication and accepted auth UI | Verified locally | Node regression suite and runtime defect protections are passing; do not redesign. |
| Customer favourites and editable reviews | Implemented locally | Shared KMP UI, secured APIs and review regression coverage; hosted/runtime acceptance pending. |
| Professional pricing and payout-account security | Implemented locally | Checkpoints `6c3a58b`, `aa381a6`; Node tests and Webpack build pass. |
| Professional scheduling persistence | Source implemented | AgentBreak schema/migration, CRUD/copy actions, atomic RPC, KMP controls and break-aware slots; hosted migration/concurrency verification pending. |
| Professional earnings/payout screens | Source implemented | Authoritative earnings/payout detail/history and masked payout-method screen; financial transfer acceptance pending. |
| Customer tracking/payment recovery | Source implemented | Persisted live location, secured publish/read, native providers, map markers and navigation launch; map credentials/runtime acceptance pending. |
| Admin Web | Source implemented for current queue | Premium booking/payout/support surfaces and support resolution actions; authenticated browser acceptance pending. |
| Rewards | Policy-gated | See `docs/REWARDS_OWNER_DECISIONS.md`; no balances/redemption fabricated. |
| Android | Manual verification pending | Owner must compile and run current source in Android Studio; no new build run in this release-preparation pass. |
| iOS | Source parity/readiness | See `docs/IOS_SIMULATOR_RELEASE_CHECKLIST.md`; macOS/Xcode runner required. |
| Hosted integration | Owner-controlled | Sanitized package at `C:\Users\venuc\Desktop\BookAmigo-Marketplace-Owner-Review.zip`; migrations/deployment not executed. |

Next P0 work: owner migration review, native map credential/runtime acceptance, FCM delivery acceptance, and manual Android/iOS verification. Do not reopen completed auth, favourites, review, pricing, scheduling, payout or location contracts without a regression.

## 2026-12-11 delivery delta

| Requirement | Status | Evidence / blocker |
|---|---|---|
| Live location persistence and secured publish/read | Source implemented | Checkpoints `a84139c`, `b019840`; migration `20261213_live_location.sql`; hosted migration pending. |
| Android/iOS location provider wiring | Source implemented | Fused provider, CLLocationManager, permission declarations; manual platform compilation pending. |
| Account retention-safe deletion | Source implemented | Checkpoint `1794f6a`; active bookings block deletion; no destructive development test run. |
| Notification preferences | Source implemented | Checkpoint `48dc57b`; migration `20261214_notification_preferences.sql`; centralized dispatch and booking/chat producers at `cfa0548`, `255c087`; FCM delivery acceptance pending. |
| Support tickets and Admin resolution | Source implemented | Checkpoints `ed6e524`, `35b2b19`; migrations through `20261215`; hosted/admin runtime pending. |
| Payout method management | Source implemented | Masked UPI/bank contracts and shared screen; real financial transfer testing deferred. |
| Map rendering/navigation | External configuration pending | Authorized coordinates exist; Google Maps SDK keys and native runtime acceptance required. |

> Baseline v0.1 | 2026-12-02 | Planning draft; implementation and verification pending. Owner approvals are recorded in DECISION_LOG.md.

As of 2026-12-02: planning pack created outside actual workspace. No application modifications, builds, database operations, Git commits or IDE verification performed by this document creation.

| Item | Status | Evidence / next action |
|---|---|---|
| Product scope and brand | Agreed in conversation | PRD / DESIGN |
| Existing code archive | Static inspection only | SOURCE_AUDIT; recover complete workspace |
| Stitch export | Received, final approval pending | 13 frames; confirm approved versions |
| Skills | 10/10 packages installed in `%USERPROFILE%\.gemini\config\skills\` | Reload Antigravity IDE to verify live discovery |
| OpenSpec | Initialized (`1.10.0`) for Antigravity | `openspec/config.yaml` and `.agent/` (6 skills, 6 workflows) created |
| Graphify | Code-only AST analysis complete | `graphify-out/graph.json`: 90 code files, 391 nodes, 808 edges, 24 communities |
| Git baseline | `ad72146` (`backup/original-baseline`) | Branch `feature/backend-foundation-wp1-wp2` created |
| WP1 (Dependencies) | Complete (`package-lock.json` generated) | `npm install` (595 pkgs), `npm run lint` PASS, `tsc --noEmit` blocked on missing `@/lib/*` & `./actions`, `npm audit` 10 vulns (9 high, 1 critical in `next@16.2.12`) |
| WP2 (Database) | Offline schema & client complete | `prisma/schema.prisma` (18 models), `.env.example`, `prisma validate` PASS, `prisma generate` (v7.10.1) PASS; live DB migration pending |
| Mobile technology | Proposed KMP/Compose | Owner confirmation and compatibility spike |
| macOS/Xcode | Unverified | Arrange actual iOS build/testing |
| Supabase/auth/backend | Unverified | `src/lib`, `prisma/`, `.env*`, and `node_modules/` absent in workspace |
| Phase 0C | Completed (blocked on Git author) | Local internal backup created at `%USERPROFILE%\.gemini\antigravity\backups\bookamigo-internal-baseline`; OpenSpec `phase-0c-baseline-protection` created; awaiting `git config --local user.name` & `user.email` |
| Mobile env check | Stalled `task-136` cancelled; lightweight check complete | JDK 21, Android Studio, and `%LOCALAPPDATA%\Android\Sdk` present; `JAVA_HOME`, `ANDROID_HOME`, `ANDROID_SDK_ROOT`, `gradle`, and `adb` not in `PATH`/env |
| Phase 1C (WP2A/2B/3/4) | Complete on `feature/phase-1c-security-shared-auth` | `next@16.4.6` patched (0 critical vulns); `src/lib/{env,db,money,status,geo,icons,business,auth,superAdminKey}.ts` created; `npm run lint` PASS; `money` & `geo` tests PASS |
| Phase 1D (WP4A/5/6) | Complete on `feature/phase-1d-auth-customers-catalog` | `npm test` (5/5 PASS via `tests/register-ts.mjs`), `npm run lint` PASS; `src/lib/{address,customerLocation,agents,pricing,startingRates}.ts` created |
| Phase 1E (WP7) | PARTIAL on `feature/phase-1e-booking-availability` | `npm test` (7/7 PASS), `npm run lint` PASS (0 errors/0 warnings); `weeklyHours`, `agentSchedule`, `slots`, `booking.service` created; DB concurrency tests BLOCKED (no local PostgreSQL) |
| Phase 1F (WP8) | PARTIAL on `feature/phase-1f-payments-finance` | `npm test` (9/9 PASS), `npm run lint` PASS; `razorpay`, `razorpayCheckout`, `wallet`, `coupons`, `payouts` created; DB concurrency & live Razorpay tests BLOCKED |
| Phase 1G (WP9) | PARTIAL on `feature/phase-1g-communication-realtime` | `npm test` (12/12 PASS), `npm run lint` PASS; `chatActions`, `activity`, `firebaseConfig`, `firebasePhoneAuth`, `locationTracking`, `notifications` created; Stitch dir excluded in `.gitignore`; DB/FCM/Supabase Realtime live tests BLOCKED |
| Security Audit | Read-only audit complete | `SECURITY_AUDIT_REPORT.md` created: 0 Critical, 3 High (`HIGH-01` missing RBAC in admin actions, `HIGH-02` IDOR in agent/customer actions, `HIGH-03` 7 transitive npm audit advisories), 1 Medium (`MED-01`), 1 Info (`INFO-01` PASS) |
| Production | Not authorized | No deployment |

## Entry template
Date / phase / feature ID / branch / before commit / changed files / skills / commands and results / evidence / blockers / approvals / after commit / next action. Never mark complete on a plan, mock or unexecuted test.
