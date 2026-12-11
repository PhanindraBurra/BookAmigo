# Native iOS Simulator Readiness

Native iOS runtime verification is deferred until a macOS runner is available.

Required owner environment:

- macOS runner with Xcode version compatible with the project Kotlin/Compose toolchain.
- Apple Developer account access for signing only when device/distribution testing is required.
- Firebase iOS app registration and `GoogleService-Info.plist` supplied through the approved secret/file channel.
- APNs capability and development APNs key/certificate for native Firebase Phone Auth fallback and FCM.
- Supabase marketplace HTTPS origin configured through the iOS build environment; no emulator-only hostnames.
- Location permission strings and background/foreground tracking policy reviewed before enabling live tracking.

Verification sequence:

1. Run the shared commonMain test suite.
2. Build the unsigned iOS simulator target without distribution signing.
3. Launch on an iOS simulator and verify login, schedule, booking, chat, notifications and error states.
4. Run physical-device checks only after signing and Firebase/APNs configuration are approved.
5. Record simulator compilation separately from signed device and hosted acceptance.
