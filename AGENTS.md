# BookAmigo Mobile QA

- Android mobile changes require emulator-based visual QA before handoff.
- Use `mobile/local.properties` and the absolute SDK `platform-tools/adb.exe` path; do not assume `adb` is on PATH.
- Build the debug APK, install it on a dedicated AVD, clear only that test app's data when needed, and capture named screenshots for each changed screen/state.
- Compare screenshots against the approved design references and record real emulator/device blockers in the final report.
- Preserve Kotlin Multiplatform Android/iOS parity; native iOS verification remains deferred unless a macOS runner is available.
