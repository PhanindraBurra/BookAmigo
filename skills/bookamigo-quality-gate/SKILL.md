---
name: bookamigo-quality-gate
description: Run BookAmigo's scoped implementation, regression, build, emulator, visual, and Git acceptance gate.
---

# BookAmigo quality gate

Use this project skill for every coherent mobile, backend, or Admin Web package. Keep the scope delta-based.

1. Read the affected OpenSpec requirement and `PROGRESS.md`; query `graphify-out` when parent/child impact is unclear.
2. Apply Superpowers systematic debugging for defects and verification-before-completion before claiming closure.
3. Apply Ponytail for the smallest complete correction. Use Impeccable, Taste, and Hallmark for approved visual fidelity; use Cloudflare Security Audit for auth, tokens, uploads, tracking, or payments.
4. Run the scoped gate in `scripts/verify-bookamigo.ps1`. Mobile scope must build, verify APK provenance, boot the dedicated AVD, install, launch, capture named screenshots, and perform required gestures/keyboard checks.
5. Compare runtime captures with approved references. A source edit, compile, or static screenshot does not close a defect.
6. Record each defect in `docs/QA_DEFECTS.md` with root cause, regression protection, evidence, status, and checkpoint.
7. Finish with `git diff --check`, relevant tests, APK hash when mobile, and a clean local Git checkpoint. Report genuine blockers only.

Never add production authentication bypasses or test fixtures to production flows. Never upload secrets or deploy without explicit owner approval.
