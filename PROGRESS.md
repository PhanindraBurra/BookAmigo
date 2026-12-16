# BookAmigo — Development Progress

## Customer Home appearance correction
- Checkpoint `950c018` Style C Home visuals preserved.
- Checkpoint `b8143dc` dynamic appearance additions reversed per owner decision.
- Fixed light palette, explicit authentication field contrast, and Android system-bar scrims implemented.
- Persistent authentication remains preserved from `7e34823`.
- Owner Android Studio visual testing pending; no Android build, emulator, ADB, or Gradle run in this correction.

## Customer Home final correction
- Added compact active-search presentation with clear action, synonym-aware local matching, result cards, loading, empty, error, retry, and no-hero search state.
- Removed technical session-restoration copy; secure startup routing and credential handling remain unchanged.
- Approved three-service catalogue remains backend-driven; hosted activation is still owner-controlled and unexecuted.
- Recovery review found the prior Back callback captured the initial Login screen; the callback now tracks the current screen and Home search handler. Debug build ID logging is limited to the Android debug variant.

## Verified Baseline
- **Backend Unit Tests**: `26/26` passing (`npm test`)
- **Live PostgreSQL Integration Tests**: `2/2` passing (`tests/integration/db.test.mjs` against `BookAmigo-Dev`, including `Serializable` booking concurrency test)
- **TypeScript**: `0` errors (`npx tsc --noEmit`)
- **Next.js Production Build**: `56/56` routes passing (`npx next build --webpack`, including `/api/health`)
- **Prisma Migrations**: `0001_init` through `0005_realtime_rls` applied on `BookAmigo-Dev`

## Status Legend
- **Backend/DB**: Automated unit (`26/26`), live DB integration (`2/2`), TypeScript (`0` errors), and Next.js production build (`56/56` routes) **VERIFIED**.
- **Mobile Source (Android + iOS)**: **SOURCE IMPLEMENTED / RUNTIME UNVERIFIED** (pending owner-local Android APK build & physical-device verification; iOS native compilation deferred to GitHub macOS Runner).
- **WP15-Q**: **IN PROGRESS** (source fixes committed; runtime & Stitch visual acceptance pending).

## Independent source-review correction batch (d58e0d4 follow-up)
- **P0 booking/session security**: SOURCE IMPLEMENTED / LOCAL TYPE + REGRESSION VERIFIED. Added deleted-account tombstones and current DB-backed Edge authorization, serializable Next.js booking idempotency, and atomic stale-location writes. Hosted migration, PostgreSQL concurrent-session execution and Android/iOS runtime remain pending owner-controlled verification.
- **P1 financial/privacy corrections**: SOURCE IMPLEMENTED / LOCAL VERIFIED. Wallet and earnings totals now aggregate authoritative records; raw bank credentials fail closed until an approved encrypted provider-reference integration; live-location eligibility remains enforced by active-booking checks.
- Migration package: 20261216_security_concurrency.sql with separate rollback and scripts/verify-booking-concurrency.sql; not applied remotely.

## Completed Source Packages
- **Marketplace Edge Package C (local verified)**: Booking detail/status history, cancellation, rescheduling, professional lifecycle transitions, customer wallet read model, notification unread read model, protected route dispatch, and ordered owner-review SQL/rollback package. Deno marketplace handlers: `7/7`; Node 24 regression suite: `39/39`. Remote migration/deployment and hosted acceptance remain pending owner execution.
- **Firebase OTP & FCM**: Backend JWKS ID-token verification (`/api/v1/auth/otp`), atomic PostgreSQL `OtpRateLimit`, FCM HTTP v1 (`/api/v1/device-tokens`), Android `MainActivity.kt` & iOS `BookAmigoApp.swift` bridges, `PhoneOtpScreen.kt` (`+91` 10-digit input, `BILLING_NOT_ENABLED` friendly fallback).
- **Firebase Phone Auth owner update**: Blaze billing is acknowledged; native Phone Auth restrictions were removed. Verified Android package `com.bookamigo.app`; debug SHA-1 `EF:AE:95:43:8D:5B:20:A6:D9:BA:C1:32:D4:45:E7:4B:92:62:CF:2D`; debug SHA-256 `00:EC:62:EF:4A:37:AC:4D:20:8B:B6:A8:E6:17:5B:82:A7:00:38:89:F3:11:81:C4:D3:D4:6E:18:EA:7F:28:7A`. APK/runtime verified; live SMS delivery remains pending until Firebase Console Phone provider, India SMS region, fingerprints, and fictional test numbers are confirmed.
- **Supabase Storage & Realtime**: Signed upload/download URLs (`/api/v1/storage/signed-url` for `verification-docs`, `profile-photos`, `service-images`), private channel auth (`/api/v1/realtime/auth`), `BookingRealtimeManager.kt` (bounded 500-message dedup, backoff, `BookingChatScreen` integration).
- **WP15B & WP15C**: `AgentJobsScreen` (`observeSyncTicks`, `busyJobId` try/finally guard, `Accept`/`Reject`/`Start Job`/`Complete Job`/`Chat`), `AgentDashboardScreen` (earnings summary).
- **WP16 (Admin Web)**: Verified `AdminChrome.tsx` Emerald Premium palette (`#FAF6EE`, `#EDE4D3`, `#0B1739`) and 11 Admin routes (`/admin/dashboard`..`/admin/audit-log`).
- **WP16 Admin revamp**: Dashboard now presents live operational KPIs, recent bookings, attention queues and responsive premium chrome; duplicate mobile navigation was removed. Browser gate verified unauthenticated redirect and friendly invalid-admin error. Authenticated admin interaction remains pending because no local admin credentials are configured.
- **Supabase Realtime key audit**: `SUPABASE_JWT_SECRET` is server-only and required by `/api/v1/realtime/config`; it is absent in the current local environment, so live private-channel handshake remains correctly fail-closed. The reported 30→31 change was the Firebase native-flow regression; the Admin regression added the current 32nd test. Current suite is 32/32.
- **WP17 (SOURCE IMPLEMENTED / LIVE PENDING)**: Authenticated `/api/v1/realtime/config`, Ktor WebSocket transport using Supabase Phoenix `phx_join`, booking-channel authorization, cancellation with flow lifecycle, and bounded message resync; live verification requires configured public Supabase keys and a reachable hosted API.
- **Auth runtime defects (VERIFIED)**: root cause was the authenticated shell's unconditional `padding(innerPadding).padding(20.dp)` in `BookAmigoApp.kt`, combined with the auth scaffold's own safe-area/scroll handling. Auth now receives the full root viewport and owns one scroll container; initial, keyboard and validation-error runtime states were verified on `Medium_Phone`.
- **Auth regression protection (VERIFIED)**: `tests/unit/mobile-auth-layout.test.mjs` asserts the root auth viewport branch, exactly one auth scroll container, no artificial minimum viewport, safe-area/IME handling, shared HardHat geometry and friendly error mapping.
- **AUTH-005 OTP verification layout**: Source corrected to one logical six-digit input with six visual cells, stable full-width Verify OTP, separate Resend OTP/countdown and Change Number. The debug-only `BOOKAMIGO_OTP_FIXTURE` renders this stage without authenticating or entering production navigation; `qa/runtime-otp-fixed/otp-verification-fixture-full.png` provides runtime evidence. Responsive/state assertions cover error/loading/disabled paths in `tests/unit/firebaseOtpFcm.test.mjs`. Defect status is **RUNTIME FIXTURE VERIFIED / LIVE SMS PENDING**; genuine Firebase SMS delivery and token exchange remain open pending Firebase Console fictional test-number configuration or reachable physical-device SMS.

## Deferred External Dependencies (D17)
- Cloud hosting (Vercel/Railway)
- Razorpay test/live credentials (`NEXT_PUBLIC_RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET`)
- Google Maps API key (`NEXT_PUBLIC_GOOGLE_MAPS_API_KEY`)
- Firebase SMS billing (Blaze plan) — owner activated; native Android/iOS OTP flow and Play-Integrity-compatible app verification are source-verified. Live SMS delivery remains pending Firebase Console fictional test-number configuration or a real device/number.
- Native iOS compilation on GitHub macOS Runner
- Owner-local Android APK build & physical-device runtime verification (`cd mobile; .\gradlew.bat :android:clean :android:assembleDebug; cd ..; .\mobile\scripts\verify-apk.ps1`)

## Booking guard correction follow-up (9c814b4)
- **Source implemented**: shared agent advisory lock key is now agent:<profile-id> for booking triggers and schedule-copy writers. The additive writer guard validates professional approval/service eligibility, working hours, breaks, time-off, future time, duration, and active overlap while skipping those checks for status-only lifecycle updates.
- **Local verification**: focused source regression plus Node, TypeScript, and Deno handler checks are required before checkpoint; PostgreSQL concurrency remains owner-controlled and unexecuted.

## Customer Home screen acceptance record (2026-12-12, checkpoint 7070b89 follow-up)
- **Reference**: `docs/stitch_bookamigo_marketplace_design_system/stitch_bookamigo_marketplace_design_system/customer_mobile_homepage/code.html` and `bookamigo_design_system.md`.
- **Source implemented**: compact Rajahmundry location header, profile entry point, notification action, premium search label, bridge hero, branded greeting, service discovery states, real category loading/retry/empty handling, and shared bottom navigation integration.
- **Functional status**: source implemented; focused regression passed; owner manual Android Studio interaction and screenshot comparison required.
- **Runtime status**: not visually accepted; no Android build/emulator run per owner instruction. Native iOS simulator remains pending macOS access.
- **Known asset constraint**: the repository contains the approved Rajahmundry hero asset; category photography assets are not present locally, so no fabricated or remote category imagery was introduced.
- **Targeted Home follow-up**: the location header now opens the dedicated saved-address selector instead of Profile. The selector is source-implemented with real address loading, selection, retry and empty states; the owner must verify that the selected address is carried into booking/dispatch in the next integration pass.
- **Required category imagery**: add licensed/original optimized assets with these filenames and targets before visual acceptance: `service_category_ac_repair.webp`, `service_category_cleaning.webp`, `service_category_plumbing.webp`, `service_category_electrical.webp`, `service_category_appliance.webp`, `service_category_painting.webp`, `service_category_salon.webp`, `service_category_pest_control.webp`; target 640×640 px, WebP, square crop, sRGB, under 120 KB each, with a branded navy/gold placeholder fallback. No matching local assets or reusable Stitch-export files were found.

## Initial launch service scope (Home milestone)
- Launch-enabled categories are backend-controlled and must initially be limited to Electricians, Plumbers and House Cleaning; the Home UI consumes only `isActive=true` categories and does not hardcode this list.
- Future catalogue remains retained for Admin Web activation: Home Cooks, Elder Care, Babysitters, Handymen, Gardening, Tech Support, Drivers, Rent a Car, Packers & Movers, Tutors, Personal Trainers, Laundry, Saree Draping, Bridal Makeup and Flower Decorations.
- Server-side booking/dispatch must reject inactive categories while preserving historical bookings. Nearest eligible-professional dispatch must support rejection and timeout fallback for the three launch services.
- A safe data migration is still owner-review work; no remote category state was changed in this Home milestone. No SOW/PRD/DECISION_LOG files exist in this checkout, so this record is retained here pending document reconciliation.

## Launch category activation package (Home milestone)
- Original generated assets: `mobile/shared/src/commonMain/composeResources/drawable/service_category_electrical.webp`, `service_category_plumbing.webp`, `service_category_cleaning.webp`; each is 640×640 sRGB WebP and under 120 KB.
- Forward migration prepared: `supabase/migrations/20261219_launch_category_activation.sql`.
- Rollback prepared outside forward discovery: `supabase/rollback/20261219_launch_category_activation.rollback.sql`.
- The migration snapshots current category flags, enables only recognized electrician/electrical, plumber/plumbing and home/house-cleaning identifiers, disables all other categories without deleting records, and adds an insert trigger rejecting bookings for inactive categories. It is not applied remotely.

## Customer Home alignment and Service Category Details (3561c17 → current)
- **Home alignment**: category cards now use equal intrinsic row height, identical square image ratios, and a shared 82dp minimum label panel so House Cleaning wraps without extending below the other launch cards. Complete backend names remain untruncated.
- **Screen 02 source implemented**: reusable `CustomerServicesScreen` now derives category imagery, description, service loading, search, configured-price sorting, missing-price handling, and service selection from the selected category/API response. It uses a compact back/address app bar and category-specific hero rather than the generic global header.
- **Regression status**: focused mobile regression remains 9/9; `git diff --check` passed. Android Studio visual/interaction acceptance remains owner-pending; no Android build or emulator run was performed.
- **Service configuration dependency**: no prices, durations, availability, or duplicate service records were invented. Owner/Admin catalogue configuration is required before services become bookable.

## Approved service-card iconography refinement (current)
- **Reference applied**: owner-provided photographic card reference with Electricians lightning, Plumbers tap, and House Cleaning broom symbols in navy/gold circular badges.
- **Source implemented**: reusable `ServiceCategoryIconBadge` in shared components; launch-category aliases map to semantic vector icons and unknown categories retain a neutral fallback. The badge is positioned at the photo top-left on Home cards and the selected-category hero; duplicate label-panel icons were removed.
- **Acceptance status**: focused Node regressions 9/9 and `git diff --check` passed. Android Studio visual acceptance remains pending; no runtime claim is made.

## Final Home icon placement correction and Screen 02 refinement
- **Home correction**: service badges no longer overlay photographic subjects. Each launch card now places its semantic gold icon above the complete category name inside the shared navy label panel, with equal intrinsic row sizing and reserved two-line height.
- **Category details**: the reusable screen now uses category-specific headings (Electrical services, Plumbing services, Professional home cleaning), compact category search with supported synonyms, and the existing real service response/price states. The category hero remains photographic and unobstructed.
- **Acceptance status**: focused Node regressions 9/9 and `git diff --check` passed. Runtime visual and interaction acceptance remains owner-pending.

## Service Category banner correction
- **Root cause**: the existing square 640×640 category thumbnails were placed in a wide 152dp container with `ContentScale.Crop`; the resulting crop removed the top of the subject, while the `.90` navy gradient obscured the remaining photograph.
- **Source correction**: category banners now use a fixed, consistent 176dp composition with non-destructive `ContentScale.Fit` imagery and a separate compact navy caption section. Important subjects remain visible and no overlay covers faces/tools.
- **Asset dependency**: `service_banner_electrical.webp`, `service_banner_plumbing.webp`, and `service_banner_cleaning.webp` (1280×720 WebP, sRGB, target <180KB) are not present locally. The current source safely uses existing square assets until approved landscape assets are supplied; no stretched or fabricated assets were added.
- **Acceptance status**: focused source regression and diff checks pass; owner Android Studio visual testing remains required at 320/360/393/412dp.

## Dedicated landscape category banner assets
- **Source assets generated**: `service_banner_electrical.webp`, `service_banner_plumbing.webp`, and `service_banner_cleaning.webp` are original generated photographs with visible faces, hands, tools, and residential context.
- **Asset verification**: each is 1280×720, WebP, sRGB, and below 180KB (`61,648`, `70,526`, and `80,256` bytes respectively).
- **Integration**: `CustomerServicesScreen` now selects these assets by stable category slug; square `service_category_*` thumbnails remain unchanged for Home cards.
- **Acceptance status**: focused Node regressions 9/9 and `git diff --check` passed. Owner Android Studio visual approval remains pending.

## Customer Profile, Alerts and Bookings milestone
- **Profile**: account dashboard identity copy now uses the actual name/email and avoids the unsupported “Phone verified via OTP” claim; existing edit, address, logout, deletion, shortcut navigation, and secure API actions are preserved.
- **Bookings**: added horizontally scrollable All/Upcoming/In progress/Completed/Cancelled filters, truthful empty-state copy, and a functional “Book a Service” return to Home. Existing payment/status/timeline rendering remains server-backed.
- **Alerts**: notification history now separates loading, API error, successful empty, unread-only filtering, read updates, and preference controls. The “all caught up” state is not rendered on request failure.
- **API status**: local Marketplace routes for `customer/bookings`, `notifications`, and `notifications/preferences` exist and enforce authenticated claims; hosted runtime acceptance was not performed in this scope and remains owner deployment/verification work.
- **Verification**: focused Node regression 9/9 and `git diff --check` passed. Android Studio runtime/visual acceptance remains pending.

## Customer dashboard hosted integration and logout
- **Profile logout**: added a bottom-of-profile red outlined Log out action with the required confirmation dialog, duplicate-action guard, existing server logout call, secure local session clear, authenticated-root replacement, and back-stack clearing through `replaceRoot(Screen.Login)`. The existing offline-safe `BookAmigoApiClient.logout()` behavior is reused.
- **Contract trace**: local mobile paths match Marketplace routes: `GET /customer/bookings`, `GET /notifications`, `GET/PATCH /notifications/preferences`, and `/customer/profile` via the existing client. Local handlers enforce JWT claims and customer ownership filters.
- **Hosted status**: read-only marketplace health could not be reached from this managed environment (`No such host is known`); therefore deployed build identity, authenticated empty-list behavior, notification persistence, and data-isolation acceptance remain unverified. No remote deployment or SQL was attempted.
- **Owner action**: from authenticated PowerShell, run the existing `scripts/deploy-marketplace-verified.ps1 -VerifyOnly` after setting `SUPABASE_ACCESS_TOKEN`; then exercise the authenticated customer smoke tests for bookings, notifications, preferences, profile, and cross-account isolation.

## Marketplace v8 owner upgrade package
- Prepared `scripts/owner-marketplace-v8-upgrade.sql` with prerequisite abort checks, additive LiveLocation/NotificationPreference/SupportTicket objects, the confirmed missing RPC definitions, restrictive grants, and no migration-history writes.
- Prepared `scripts/verify-marketplace-v8-upgrade.sql` for table, function signature, RLS, trigger, and routine-privilege verification.
- Remote SQL and deployment were not executed by Codex. Owner must run the migration, then verification, then the existing authenticated Marketplace deployment script.

## Marketplace v8 prerequisite correction
- **Confirmed defect**: the first upgrade stopped at missing `AgentBreak`; the production schema was older than the current local schedule model.
- **Correction**: the upgrade now creates the authoritative additive `AgentWeeklyHour`, `AgentTimeOff`, `AgentBreak`, and `BookingRequestIdempotency` definitions before prerequisite validation, then installs the shared schedule writer lock and booking writer guard.
- **Verification expansion**: the verification SQL now checks those tables, required columns, RPC signatures, RLS/triggers, and routine privileges.
- **Safety**: transaction wrapper, fail-fast dependency checks, `IF NOT EXISTS`, no resets, no migration-history writes, and no remote execution.
- **Focused evidence**: Node regression 9/9 and `git diff --check` passed. SQL execution remains owner-controlled and unexecuted here.

## Complete Marketplace v8 dependency synchronization
- **Confirmed second defect**: production also lacked `Favorite`; this was not part of the first prerequisite chain.
- **Correction**: the upgrade now includes the authoritative `Favorite` definition from `20261211_customer_engagement_rpc.sql`, including its unique `(userId, agentId)` constraint and lookup index.
- **New preflight**: `scripts/preflight-marketplace-v8-upgrade.sql` reports every expected table/function, present state, source definition, columns, RLS flags, and relevant triggers as readable rows in one execution.
- **Verification expanded**: Favorite and favorite RPC presence are now included in post-upgrade verification.
- **SQL execution status**: no isolated PostgreSQL server is available in this environment; migration compatibility is source-reviewed only, not execution-verified. Owner must run the preflight and review all rows before applying the upgrade.

## Marketplace v8 complete prerequisite pass
- Added the authoritative Favorite table and its unique user/professional constraint.
- Added the existing favorite-toggle and review-submit RPC definitions to the upgrade and all preflight/postflight checks.
- Added `scripts/preflight-marketplace-v8-upgrade.sql`, which returns readable rows for every required table/function, columns, RLS flags, and relevant triggers in one execution.
- PostgreSQL execution remains unavailable locally; no SQL compatibility or concurrency result is claimed until the owner runs the preflight and migration in a disposable/production-approved database.

## Production catalog correction (delivery blocker)
- Corrected all RLS catalog inspection to use `pg_catalog.pg_class.relrowsecurity` and `relforcerowsecurity` joined to `pg_catalog.pg_namespace`; no script reads `forcerowsecurity` from `pg_tables`.
- Confirmed production inventory is reflected: six missing tables are handled additively (`AgentBreak`, `Favorite`, `BookingRequestIdempotency`, `LiveLocation`, `NotificationPreference`, `SupportTicket`).
- Preflight and postflight report RLS for all six tables plus readable dependency rows for functions, columns, and triggers.
- No PostgreSQL runtime is available here; Node tests do not constitute SQL acceptance.

## Consolidated Marketplace v8 preflight correction
- Replaced the multi-statement preflight with one SQL statement and one result set.
- Output columns are exactly `object_type`, `object_name`, `expected`, `actual`, and `status`.
- Covers required tables, columns, enums, RPC signatures, triggers, RLS flags, and service-role table privileges.
- Status values are `PASS`, `MISSING_COVERED_BY_UPGRADE`, or `BLOCKER`.
- No migration or application code changed.
## 2026-12-15 — Existing-schema compatibility release slice

- Preserved the review-only Marketplace v8 SQL package; no migration or remote operation was executed.
- Confirmed existing-table reads remain available for customer profile, addresses, categories, active services, approved professionals, booking history/details, payment status, notification history/read state, and wallet history.
- Wallet balance now derives from all existing `WalletTransaction` rows in bounded pages instead of requiring the missing `bookamigo_wallet_summary` RPC; professional payout totals use existing `Payout` rows instead of the missing summary RPC.
- Missing production objects are isolated with explicit `FEATURE_DEPENDENCY_MISSING` (503) responses rather than generic NOT_FOUND/500 or fabricated success: transactional booking/lifecycle, schedule breaks/copy, saved professionals, notification preferences, support tickets, live location, review submission, default address, account deletion.
- Chat messages remain durable when the optional chat notification RPC is absent; the response reports `notificationDispatched: false`.
- Focused Deno execution was not available in this Windows session (`deno` is not on PATH); no test result is claimed. Owner should run the existing cached Deno marketplace tests before deployment.

## 2026-12-15 — Core booking compatibility contract

- Reconnected Marketplace booking creation to the secured `bookamigo_create_booking` RPC instead of returning a fabricated success or unsafe REST fallback.
- Added `scripts/owner-booking-compatibility.sql` as a minimum owner-approved migration: customer/idempotency locking, payload-conflict detection, active-category/service checks, address ownership, approved professional/service eligibility, Asia/Kolkata working-hours checks, time-off exclusion, overlap protection and server pricing.
- The contract intentionally creates `PENDING_PAYMENT`; automatic dispatch must run only after confirmed payment. AgentBreak-dependent break enforcement and durable rejection/fallback remain explicit release dependencies until their schema contract is approved.
- No remote SQL, deployment, Android build or database test was executed in this session.

## 2026-12-15 — Final core booking correction batch

- Corrected the compatibility SQL to add the missing `Booking.idempotencyKey` column/index, keep customer-scoped canonical fingerprints in the dedicated idempotency table, return booking-only replay payloads, and accept valid replays before past-time validation.
- Added explicit active/suspended account checks, AgentService eligibility, professional-specific pricing, AgentBreak exclusion, and shared `bookamigo:agent:<id>` advisory locks.
- Added source-level post-payment nearest eligible professional assignment and rejection fallback in `bookingDispatch.ts`; dispatch requires real address/professional coordinates and never fabricates an assignment.
- Razorpay capture now moves a paid booking to `AWAITING_AGENT` before dispatch. Booking creation remains `PENDING_PAYMENT`.
- Source review completed; npm tests were attempted but the installed Node runtime rejected `--experimental-strip-types`. No PostgreSQL or hosted execution was performed.

## 2026-12-15 — Durable dispatch integration

- Added `scripts/owner-dispatch-compatibility.sql` with durable `DispatchOffer` state, expiry timestamps, rejection/expiry exclusion, candidate exhaustion, agent-level and booking-level advisory locks, nearest eligible professional selection, and transactional accept/reject handling.
- Added hosted Marketplace `/agent/jobs/:id/accept` and `/agent/jobs/:id/reject` routes backed by the dispatch RPC.
- Shared KMP agent accept/reject calls now target Marketplace Edge rather than only legacy Next.js routes.
- Razorpay capture invokes the database dispatch function; payment remains authoritative if dispatch is temporarily unavailable and expiry processing can retry later.
- Source wiring is complete, but hosted acceptance requires manual execution of the dispatch SQL and a Supabase scheduled invocation of `select public.bookamigo_expire_dispatch_offers();` every minute.

## 2026-12-16 — Customer dashboard active-route correction

- Root cause: the customer bottom navigation in `BookAmigoApp.kt` did reach `CustomerBookingsScreen` and `NotificationsScreen`, but Profile was an inline legacy form in the shell. The premium profile work was not an active composable route; it was effectively unused/duplicated. Alerts and Bookings were active but still used generic section/card presentation.
- Corrected the active shared KMP routes only: Profile now renders `CustomerProfileScreen`; Alerts now has compact All/Unread filters and notification-type icons; Bookings now has a compact premium heading while retaining API loading/error/empty/retry and booking actions.
- Preserved bottom navigation, authentication/logout behavior, Customer Home, service screens and backend changes.
- Runtime visual acceptance remains pending owner Android Studio screenshots; no Android build, emulator or ADB task was run.

## 2026-12-16 — Customer common scaffold correction

- Root cause confirmed in `BookAmigoApp.kt`: the authenticated parent `Scaffold` injected the legacy navy `BookAmigoTopBar` plus a full-width `BookAmigoSecondaryButton` Back control for non-Home screens. This affected the active Profile, Alerts and Bookings routes regardless of their internal composables.
- Replaced the parent header with `BookAmigoCompactTopBar`: warm cream for primary customer destinations, compact arrow only for nested routes, and preserved stack/back behavior.
- Removed the extra uniform content padding that compounded Scaffold insets; content now respects the actual top/bottom safe areas and retains horizontal margins.
- Replaced Profile shortcut placeholder glyphs with shared vector icons and retained secure logout, profile actions and navigation.
- Added the requested visual corrections to active Alerts and Bookings presentation without changing API behavior.
- No Android build/emulator/ADB run; runtime visual acceptance remains pending owner Android Studio screenshots at 320/360/393/412dp and enlarged font scale.

## 2026-12-16 — Bookings screen integration correction

- Active KMP path verified: `GET https://bndavxvdlrmfumiywbcs.supabase.co/functions/v1/marketplace/customer/bookings` with the stored Bearer token. Local `supabase/functions/marketplace/index.ts` owns this route, filters by `claims.userId`, and returns `{ ok, data: { bookings, pagination }, buildId }`, including an empty 200 list.
- Root cause of hosted `NOT_FOUND`: the deployed Marketplace build remains `marketplace-read-v1-a2dbff2`, while the local route is in `marketplace-security-v8-d14d4fa`. This is a deployment mismatch, not a missing-bookings empty state.
- Bookings UI now has one compact heading, icon refresh, navy/gold filter chips, branded empty calendar state, golden Book a Service action, and preserved loading/error/retry/filter/card behavior.
- No unrelated screen, database or migration changes were made. Runtime acceptance remains pending owner deployment and Android Studio verification.

## 2026-12-16 — Marketplace deployment gate correction

- Root cause: the shell resolved Node 20.19.6 from an fnm multishell before the installed Node 24.14.0, so `npm test` failed on `--experimental-strip-types`; the deployment script did not check Deno/Node exit codes before continuing.
- `scripts/deploy-marketplace-verified.ps1` now pins an existing Node 24 executable, validates pinned Supabase CLI syntax, checks every native exit code immediately, stops before deploy on failed tests, verifies project/function presence, checks both health route shapes, parses the response build ID, rejects mismatches, and exits nonzero with sanitized diagnostics.
- Node 24 regression suite was executed directly: 54 passed, 1 pre-existing failure in `customer-premium-ui.test.mjs` expecting the older Home copy. No production deployment was run.
- Read-only hosted inspection was blocked by managed DNS: `No such host is known` for both marketplace health route shapes.

## 2026-12-16 — Deployment CLI stderr handling

- Root cause: Windows PowerShell merged native stderr with stdout via `2>&1`; `$ErrorActionPreference = Stop` treated Supabase's informational CLI update notice as a terminating error before exit-code validation.
- `Invoke-NativeChecked` now captures stdout/stderr through `System.Diagnostics.Process`, uses the native exit code as the success signal, logs only sanitized stderr metadata, and still fails closed on nonzero exit codes.
- Local mock harness executed: informational stderr, CLI failure, Deno failure, Node failure, and Preflight no-deploy behavior passed.
- The mock harness now snapshots value/existence for all modified process variables, uses only a synthetic token, restores PATH and variables in `finally`, and verifies the parent environment is unchanged after the failure path.

## 2026-12-16 — Customer Bookings authorization correction

- Runtime defect traced to the shared authenticated GET path: expired Marketplace access responses were returned directly as `UNAUTHORIZED` without one coordinated session refresh/retry. The mobile request already used the stored access token and Bearer header; no authentication bypass or backend ownership change was made.
- Added one-shot refresh/retry through a non-recursive transport wrapper, with `SESSION_EXPIRED` after refresh failure and distinct 401/403/network/server customer messages.
- Removed the parent scaffold title for primary customer destinations so Bookings has one authoritative heading from `CustomerBookingsScreen`.
- Android debug build succeeded with Java 21.0.1 and Gradle 8.9. Runtime visual/hosted acceptance remains pending owner testing and external connectivity.

## 2026-12-16 — Authentication refresh-token correction

- Confirmed root cause: the custom auth contract persisted only one seven-day access JWT; no refresh token existed in `AuthResponse`, secure storage, or refresh requests. Expired access tokens therefore could not recover.
- Added separate short-lived access and long-lived refresh JWTs to the auth response, persisted refresh tokens in Android Keystore/iOS Keychain payloads, and made refresh use the stored refresh token with atomic rotated-pair replacement.
- Existing `token` field remains the access-token contract. No service-role key, password, OTP or token logging was introduced.
- Deno auth tests: 2/2 passed. Node regression: 55/55 passed. Android debug build succeeded with Java 21.0.1 and Gradle 8.9.
- Hosted acceptance remains pending deployment of the updated auth function and authenticated owner verification.

## 2026-12-16 — Authentication token-purpose hardening

- Marketplace JWT verification now accepts only `kind=access`; refresh tokens cannot authorize protected APIs.
- Auth refresh now accepts only `kind=refresh`; access tokens cannot be used as refresh credentials.
- Deno auth and Marketplace type checks passed; Node regression remained 55/55; Android debug build remained successful.
- Server-side refresh replay revocation is not yet claimable: a durable refresh-session/revocation store and logout invalidation contract require owner-approved database migration and hosted auth deployment.

## 2026-12-16 — Durable refresh-session migration prepared

- No existing session/revocation table was present in the Prisma or Supabase migration sources.
- Prepared `supabase/migrations/20261220_refresh_sessions.sql` with hashed token identifiers, session families, rotation/revocation metadata, expiry indexes, User foreign-key integrity, forced RLS and service-role-only privileges.
- Prepared `supabase/migrations/rollback/20261220_refresh_sessions.sql` separately from forward migration discovery.
- Migration is not applied. Durable refresh rotation, replay detection and logout revocation remain hosted acceptance blockers until owner approval and auth-function deployment.

## 2026-12-16 — Transactional refresh-session integration

- Added service-role-only SECURITY DEFINER RPCs for refresh-session creation, atomic rotation, replay-family revocation and logout revocation; all use a fixed `public` search path and row locking.
- Auth login, OTP exchange, refresh and logout now call those RPCs; replay rejection commits family revocation while returning a safe rejection.
- Shared KMP logout sends the refresh credential before clearing Keystore/Keychain state; rotated pairs continue to replace secure storage atomically.
- Deno auth/Marketplace checks and Android compilation were executed locally; PostgreSQL RPC execution and hosted authenticated acceptance remain pending owner-approved migration/deployment.

## 2026-12-16 — Admin dashboard demo readiness

- Audited the existing Next.js Admin Web routes and confirmed protected role-aware pages for dashboard, customers, professionals, services, bookings, payouts, disputes, support, content and audit logs.
- Corrected the shared web stylesheet to use the fixed BookAmigo beige/navy/gold palette without system dark-mode switching.
- Added real dashboard metrics for active bookings, completed bookings and pending/processing payout totals using existing Prisma records.
- Next.js Webpack production build passed. Browser visual/runtime acceptance and real-data hosted acceptance remain pending owner review.

## 2026-12-16 — Consolidated production schema repair prepared

- Prepared `scripts/owner-bookamigo-schema-repair.sql` from the authoritative AgentBreak, LiveLocation, NotificationPreference, SupportTicket, Favorite, BookingRequestIdempotency and security-concurrency migrations.
- The repair adds only the confirmed missing `User.isDeleted` column and six missing tables; it preserves existing rows and fails closed on incompatible pre-existing shapes.
- New tables are RLS-enabled with no anon/authenticated privileges and service-role-only access. No refresh-session migration or production execution was performed.
- Owner must execute the supplied migration only after reviewing the read-only preflight, then run the post-execution verification. RPC/function migrations remain a separate ordered step if the existing Marketplace preflight reports them missing.

## 2026-12-16 — Administrator credential correction prepared

- Admin login continues to use normalized email lookup, `bcryptjs.compare` against `User.passwordHash`, ADMIN role validation and suspended-account rejection; it now also rejects deleted accounts.
- Added owner-approved `scripts/reset-admin-password.ps1` and its Node helper. The reset is restricted to `admin@bookamigo.dev` and account ID `cmxd44pxj0000sotbtbr64i0c`, requires `-Approve`, verifies the BOOKAMIGO project reference, prompts twice via masked input, writes only a bcrypt hash, and records `ADMIN_PASSWORD_RESET` in `AuditLog`.
- No credentials were used or production changes executed. Runtime login and dashboard acceptance remain pending the owner running the reset command and testing `/admin/login`.

## 2026-12-16 — Administrator runtime diagnostic prepared

- Added `scripts/diagnose-admin-login.ps1` and its Node helper. It loads the same `.env.local` configuration used by Next.js, validates the approved project and confirmed administrator metadata, and reports only sanitized authentication stages.
- The diagnostic performs the actual bcrypt comparison without changing data or printing hashes/passwords. It is the required next step to distinguish a wrong password from database-target or runtime-process mismatch.
- `requireAuthenticatedUser` now rejects deleted accounts as well as suspended accounts. Browser login and dashboard access remain unverified until the owner runs the diagnostic with the password and tests the live server.

## 2026-12-16 — Standalone admin runtime correction

- Corrected `create-admin.mjs`, `reset-admin-password.mjs` and `diagnose-admin-login.mjs` to avoid importing Next.js-oriented extensionless TypeScript modules under Node 24; they now use existing `pg`, `bcryptjs` and `.env.local` loading with the same project target.
- Synthetic smoke execution passed Node 24 initialization, environment loading and bcrypt self-test. It reached the database boundary but was blocked by execution-environment DNS resolution for the Supabase pooler; no account data was changed.
- The diagnostic now reports `DATABASE_CONNECTION: FAIL` and exits safely without stack traces or sensitive output. Owner-side execution is required for account comparison and browser acceptance.

## 2026-12-16 — Self-verifying administrator reset

- Upgraded the existing reset command to verify project target, database connectivity, exact ADMIN account state, password confirmation, generated bcrypt comparison, one-row update, committed transaction and fresh persisted-hash comparison.
- The command reports real stage results and only prints `ADMIN_PASSWORD_RESET: SUCCESS` after the persisted comparison passes. Synthetic smoke execution reached the database boundary but remained blocked here by Supabase pooler DNS; no password or database row was changed.

## 2026-12-16 — Admin dashboard brownfield compatibility correction

- Confirmed dashboard crash cause: Prisma `booking.findMany()` used an implicit scalar selection, causing the runtime to request missing production column `Booking.idempotencyKey`.
- Replaced implicit booking selections in Dashboard, Bookings and Disputes with explicit fields required by each view. Booking idempotency protections and schema definitions were not removed.
- TypeScript and `git diff --check` passed. Browser/database runtime acceptance remains pending owner-side connectivity and authenticated navigation.

## 2026-12-16 — Admin route resilience pass

- Compared current Admin route inventory with `backup/original-baseline`: original modules remain present; Support is an additive route, not a replacement. Booking scalar reads are explicit in Dashboard, Bookings and Disputes.
- Added an Admin app route error boundary that preserves the authenticated shell and exposes only a safe retry state when a page data query fails.
- No database changes, mobile changes or production writes performed.

## 2026-12-16 — Admin performance baseline prepared

- No local Next.js server was listening on port 3000 in this execution, so browser response timing was not fabricated.
- Added read-only `scripts/diagnose-admin-performance.ps1` and Node helper. It measures approved-project connection latency, representative dashboard aggregates, recent-booking retrieval and warm repeats without returning records or credentials.
- Existing Prisma uses a process singleton and bounded pool (`max: 10` in the app). No pool-size or caching change was made without measured hosted evidence.

## 2026-12-16 — Admin design-system consistency pass

- Updated shared status chips to the approved cream/navy/gold-compatible semantic palette.
- Replaced implicit scalar loading with explicit selections in Customers, Services and Audit Log to reduce payloads and avoid schema-drift failures.
- TypeScript passed; browser visual acceptance and hosted performance timings remain pending owner-side runtime access.

## 2026-12-16 — Shared Admin premium components

- Added reusable `AdminPageHeader` and `AdminPanel` components and applied them to Disputes, Audit Log and Activity, which previously retained legacy flat headings/panels.
- Preserved all existing data queries, filters, forms and resolution actions. The shared palette and spacing now match the already-revamped Admin routes.
- TypeScript and diff validation passed; browser screenshots remain an owner-side acceptance dependency.

## 2026-12-16 — Admin screen completion pass

- Applied shared premium header/panel treatment to Content and Coupons and removed remaining literal null-style professional labels (`Unnamed professional`, `Contact unavailable`, `Experience not provided`).
- Preserved all existing content forms, coupon actions, status filters, permissions and database contracts.
- TypeScript passed; ESLint reports no errors and only existing warnings. Full browser screenshot acceptance remains pending.

## 2026-12-16 — Consolidated Admin visual package

- Added reusable `MetricCard` and applied it to the operational dashboard; the sidebar now uses the full approved BookAmigo logo asset when expanded and the icon mark when collapsed/mobile.
- Completed the shared premium component rollout across the existing Admin shell, dashboard, agents, customers, services, bookings, payouts, coupons, content, disputes, support, activity and audit-log routes without replacing their server actions.
- Production build passed and enumerated all Admin routes. Browser screenshot and interaction acceptance remain an explicit owner-side gate because no authenticated local server session was available here.

## 2026-12-16 — Admin shell overflow correction

- Loaded Impeccable, Taste, Hallmark, Anatomy, Superpowers and Ponytail guidance. Applied the relevant Operate-surface principles: constrained flex children, intentional table overflow only, real logo asset, responsive hierarchy and preserved data truth.
- Corrected the shell’s structural overflow with `min-w-0`, `overflow-x-clip`, and bounded dashboard grid tracks. This prevents clipped administrator identity, KPI cards and page actions while retaining table-level scrolling.
- Production build passed after the correction. Screenshot-level responsive acceptance still requires an actual browser session.

## 2026-12-16 — Premium Dashboard composition

- Loaded the installed Impeccable, Taste, Hallmark, Anatomy, Superpowers and Ponytail instructions. Applied their relevant Operate-surface guidance: strong hierarchy, one coherent visual language, constrained responsive tracks, explicit data truth and no decorative metrics.
- Rebuilt the Dashboard composition around a navy editorial operations hero, branded KPI rail, booking-health status cards, attention centre and compact live-queue table. Existing genuine Prisma metrics and shortcuts are preserved.
- Production build and TypeScript passed. A second production server could not start because port 3000 was already occupied; an HTTP preview request to that process did not complete in this environment, so no screenshot acceptance is claimed.
