# BookAmigo Mobile QA

- Android mobile changes require emulator-based visual QA before handoff.
- Use `mobile/local.properties` and the absolute SDK `platform-tools/adb.exe` path; do not assume `adb` is on PATH.
- Build the debug APK, install it on a dedicated AVD, clear only that test app's data when needed, and capture named screenshots for each changed screen/state.
- Compare screenshots against the approved design references and record real emulator/device blockers in the final report.
- Preserve Kotlin Multiplatform Android/iOS parity; native iOS verification remains deferred unless a macOS runner is available.

<!-- BEGIN:nextjs-agent-rules -->

## This is NOT the Next.js you know

This version has breaking changes — APIs, conventions, and file structure may all differ from your training data. Read the relevant guide in `node_modules/next/dist/docs/` (resolved from this file's directory; in monorepos the `next` package may not be visible from the repo root) before writing any code. Heed deprecation notices.

This block is written and re-added by `next dev` — verify at `node_modules/next/dist/server/lib/generate-agent-files.js`. Removing it from a diff only re-creates the uncommitted change; committing it with your work keeps the tree clean.

<!-- END:nextjs-agent-rules -->
