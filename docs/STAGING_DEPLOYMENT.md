# BookAmigo secure staging deployment

This project is ready for a controlled HTTPS staging deployment. Deployment approval and a hosted origin are still required before a physical-device APK can authenticate.

## Recommended host

Railway is the simplest fit for the existing Next.js server: it runs the existing `npm run build` / `npm start` process, supports a persistent service and health checks, and leaves Supabase PostgreSQL as the database. Vercel is a suitable alternative for the Next.js HTTP routes if the team prefers its managed deployment model.

Firebase App Hosting is compatible with this application without an architectural change: it provides preconfigured Next.js support, runs the existing `npm run build`/`npm start` application on Cloud Run, and exposes secrets as normal Node `process.env` values. The repository now declares Node `>=24 <25` and includes a non-secret `apphosting.yaml` run configuration. It does not replace Supabase: the app still needs the existing pooled `DATABASE_URL`, direct `DIRECT_URL` for migrations, server secrets, and a public HTTPS origin. Current Firebase guidance officially supports Next.js 13.5+ and Node 22+; this project’s Next.js 16.4.6 is above the currently listed active Next.js 15.2 line, so the owner should perform one staging rollout/build verification before production approval rather than changing the application architecture.

## Build and start

```text
Node: 24.14.0
Build: npm run build
Start: npm start
Health: /api/health
```

The service must listen on the host-provided `PORT` and must not depend on a developer workstation or `10.0.2.2`.

## Required deployment variables

Set these in the host secret manager; do not commit them:

- `DATABASE_URL`: Supabase pooled connection string for runtime Prisma traffic.
- `DIRECT_URL`: Supabase direct connection string for Prisma migrations/administration only.
- `NEXT_PUBLIC_SUPABASE_URL` and `NEXT_PUBLIC_SUPABASE_ANON_KEY`.
- `SUPABASE_SERVICE_ROLE_KEY`.
- `JWT_SECRET` and `SUPER_ADMIN_KEY`.
- Firebase public configuration plus `FIREBASE_ADMIN_CLIENT_EMAIL` and `FIREBASE_ADMIN_PRIVATE_KEY` for FCM/OTP contracts.

Razorpay variables remain deferred and must not be enabled for this staging gate. Production secrets must be separate from BookAmigo-Dev secrets.

## Database safety

Use the existing Supabase project and Prisma schema. Before release, run `npx prisma migrate status` against the deployment environment and apply only committed migrations. Do not reset or recreate the database. Use the Supabase pooled URL for the application and retain the direct URL only for migration operations.

## Mobile endpoint configuration

The debug APK default is emulator-only: `http://10.0.2.2:3000`. A physical-device build must be created only after an approved HTTPS staging origin exists:

```powershell
.\gradlew.bat :android:assembleDebug -PBOOKAMIGO_API_BASE_URL=https://<approved-staging-host>
```

Release builds reject non-HTTPS endpoints. Verify the embedded endpoint, `/api/health`, both development accounts, role routing, session restoration and logout before distributing the APK.

## Approval gate

No hosting account, DNS record, paid plan, deployment, or secret upload is authorized by this document. Owner approval is required for the selected host, staging hostname, monthly budget, and secret provisioning.

## Owner-console configuration template

Create these values in the host secret manager; replace angle-bracket placeholders and never commit the resulting file:

```text
NODE_ENV=production
DATABASE_URL=<supabase-pooled-postgresql-url>
DIRECT_URL=<supabase-direct-postgresql-url>
NEXT_PUBLIC_SUPABASE_URL=https://<project-ref>.supabase.co
NEXT_PUBLIC_SUPABASE_ANON_KEY=<supabase-anon-key>
SUPABASE_SERVICE_ROLE_KEY=<server-only-service-role-key>
SUPABASE_JWT_SECRET=<server-only-supabase-jwt-secret>
JWT_SECRET=<random-32-plus-character-session-secret>
SUPER_ADMIN_KEY=<development-only-admin-bootstrap-secret>
FIREBASE_ADMIN_CLIENT_EMAIL=<firebase-admin-service-account-email>
FIREBASE_ADMIN_PRIVATE_KEY=<firebase-admin-private-key-with-newlines-preserved>
NEXT_PUBLIC_FIREBASE_API_KEY=<firebase-web-api-key>
NEXT_PUBLIC_FIREBASE_AUTH_DOMAIN=<firebase-project>.firebaseapp.com
NEXT_PUBLIC_FIREBASE_PROJECT_ID=<firebase-project-id>
NEXT_PUBLIC_GOOGLE_MAPS_API_KEY=<restricted-maps-key-when-approved>
```

Before release, verify `DATABASE_URL` is the pooled Supabase URL, `DIRECT_URL` is used only for migrations, all server-only values are marked secret, and no `10.0.2.2`, localhost, test OTP fixture flag, Razorpay live key, or private key appears in the mobile release configuration.
