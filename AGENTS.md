# BookAmigo Mobile QA

- Android mobile changes require emulator-based visual QA before handoff.
- Use `mobile/local.properties` and the absolute SDK `platform-tools/adb.exe` path; do not assume `adb` is on PATH.
- Build the debug APK, install it on a dedicated AVD, clear only that test app's data when needed, and capture named screenshots for each changed screen/state.
- Compare screenshots against the approved design references and record real emulator/device blockers in the final report.
- Preserve Kotlin Multiplatform Android/iOS parity; native iOS verification remains deferred unless a macOS runner is available.
- Source implementation is not functional acceptance; compilation is not visual acceptance; static screenshots are not interaction acceptance.
- Previously reported defects remain open until verified with actual runtime evidence. Repeated defects require root-cause analysis, not cosmetic patches.
- Visual defects require before-and-after runtime evidence against approved references.
- Scrollable screens require gesture, keyboard, viewport and accessibility-font testing.
- Every coherent work package requires applicable regression tests and verified local Git checkpoints.
- Approved reference designs are mandatory visual acceptance criteria.
- Use the project skill at `skills/bookamigo-quality-gate/SKILL.md` and the scoped gate `scripts/verify-bookamigo.ps1` for coherent work packages.
- Definition of done: source, compilation, relevant regression tests, runtime visual evidence, interaction evidence, and a verified local Git checkpoint are all present; any unavailable dependency is recorded as a blocker.

<!-- BEGIN:nextjs-agent-rules -->

## This is NOT the Next.js you know

This version has breaking changes — APIs, conventions, and file structure may all differ from your training data. Read the relevant guide in `node_modules/next/dist/docs/` (resolved from this file's directory; in monorepos the `next` package may not be visible from the repo root) before writing any code. Heed deprecation notices.

This block is written and re-added by `next dev` — verify at `node_modules/next/dist/server/lib/generate-agent-files.js`. Removing it from a diff only re-creates the uncommitted change; committing it with your work keeps the tree clean.

<!-- END:nextjs-agent-rules -->
