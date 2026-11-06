# Original User Request

## Approved Task Prompt — 2026-11-05T19:00:19Z

Find and fix UI/UX issues across the CloudStream v4 Android application—including broken, incomplete, or overlapping elements, edge cases, and general usability flaws—delivering production-ready fixes directly on the active master branch.

Working directory: c:\Users\himanshu yadav\Desktop\cloudstream
Integrity mode: development

## Requirements

### R1. Full UI/UX Audit and Remediation
Audit and resolve UI/UX issues across all screens: Home, Search, Library, Downloads, Settings, Details/Result view, Video Player controls/overlays, TV layout vs Phone layout, Setup Wizard, Account selector, Subtitle dialogs, and Bottom sheets. Fix all broken layouts, incomplete components, overlapping views, and UI design flaws directly on the `master` branch.

### R2. Edge Case and Layout Robustness
Address UI edge cases across the application:
- Keyboard handling: fix window insets and IME interactions (`fixIme`/`windowInsets`).
- Orientation & Form Factor: handle screen rotation and aspect ratio transitions gracefully across portrait, landscape, and tablets.
- System Navigation: support 3-button navigation, gesture navigation, and edge-to-edge display modes without visual clipping or overlap.
- Visuals & Accessibility: ensure OLED dark mode contrast, correct RTL layout mirroring, zero clipping in scroll views, touch targets meeting the minimum 44pt HIG standard, and smooth animations.

### R3. Offline Build, Verification, and Deployment
All changes must compile and pass tests in offline mode:
- Compile Kotlin via `./gradlew.bat :app:compilePrereleaseDebugKotlin --offline`.
- Assemble release APK via `./gradlew.bat :app:assemblePrereleaseRelease --offline`.
- Pass all unit tests via `./gradlew.bat :library:jvmTest :app:testPrereleaseDebugUnitTest --offline`.
- Deploy and verify live on the running BlueStacks 5 emulator (`127.0.0.1:5555` / `emulator-5554`, Android 9.0 Pie / API 28, x86_64, 1080x1920) using ADB and manual inspection.

### R4. Documentation
Document every discovered UI/UX issue, its root cause, the remediation applied, and verification steps in `DOCUMENTATION.md`.

## Acceptance Criteria

### Build and Test Verification
- [ ] `./gradlew.bat :app:compilePrereleaseDebugKotlin --offline` executes successfully with zero errors.
- [ ] `./gradlew.bat :app:assemblePrereleaseRelease --offline` produces the release APK target at `C:\Users\himanshu yadav\Desktop\CloudStream-v4-Universal.apk`.
- [ ] All unit tests pass with zero failures via `./gradlew.bat :library:jvmTest :app:testPrereleaseDebugUnitTest --offline`.

### Live Deployment and Emulator Verification
- [ ] The generated APK is installed and runs on BlueStacks 5 emulator (`127.0.0.1:5555` / `emulator-5554`, Android 9.0 Pie / API 28, x86_64, 1080x1920) via ADB.
- [ ] Remediated UI screens and edge cases are verified live on the emulator using standard ADB commands and UI inspection.

### Documentation
- [ ] `DOCUMENTATION.md` is updated with a comprehensive list of all UI/UX issues resolved, implementation details, and verification results.
