# BookAmigo — Development Progress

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

## Completed Source Packages
- **Firebase OTP & FCM**: Backend JWKS ID-token verification (`/api/v1/auth/otp`), atomic PostgreSQL `OtpRateLimit`, FCM HTTP v1 (`/api/v1/device-tokens`), Android `MainActivity.kt` & iOS `BookAmigoApp.swift` bridges, `PhoneOtpScreen.kt` (`+91` 10-digit input, `BILLING_NOT_ENABLED` friendly fallback).
- **Supabase Storage & Realtime**: Signed upload/download URLs (`/api/v1/storage/signed-url` for `verification-docs`, `profile-photos`, `service-images`), private channel auth (`/api/v1/realtime/auth`), `BookingRealtimeManager.kt` (bounded 500-message dedup, backoff, `BookingChatScreen` integration).
- **WP15B & WP15C**: `AgentJobsScreen` (`observeSyncTicks`, `busyJobId` try/finally guard, `Accept`/`Reject`/`Start Job`/`Complete Job`/`Chat`), `AgentDashboardScreen` (earnings summary).
- **WP16 (Admin Web)**: Verified `AdminChrome.tsx` Emerald Premium palette (`#FAF6EE`, `#EDE4D3`, `#0B1739`) and 11 Admin routes (`/admin/dashboard`..`/admin/audit-log`).
- **WP17 (SOURCE IMPLEMENTED / LIVE PENDING)**: Authenticated `/api/v1/realtime/config`, Ktor WebSocket transport using Supabase Phoenix `phx_join`, booking-channel authorization, cancellation with flow lifecycle, and bounded message resync; live verification requires configured public Supabase keys and a reachable hosted API.
- **Auth runtime defects (VERIFIED)**: root cause was the authenticated shell's unconditional `padding(innerPadding).padding(20.dp)` in `BookAmigoApp.kt`, combined with the auth scaffold's own safe-area/scroll handling. Auth now receives the full root viewport and owns one scroll container; initial, keyboard and validation-error runtime states were verified on `Medium_Phone`.
- **Auth regression protection (VERIFIED)**: `tests/unit/mobile-auth-layout.test.mjs` asserts the root auth viewport branch, exactly one auth scroll container, no artificial minimum viewport, safe-area/IME handling, shared HardHat geometry and friendly error mapping.

## Deferred External Dependencies (D17)
- Cloud hosting (Vercel/Railway)
- Razorpay test/live credentials (`NEXT_PUBLIC_RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET`)
- Google Maps API key (`NEXT_PUBLIC_GOOGLE_MAPS_API_KEY`)
- Firebase SMS billing (Blaze plan)
- Native iOS compilation on GitHub macOS Runner
- Owner-local Android APK build & physical-device runtime verification (`cd mobile; .\gradlew.bat :android:clean :android:assembleDebug; cd ..; .\mobile\scripts\verify-apk.ps1`)
