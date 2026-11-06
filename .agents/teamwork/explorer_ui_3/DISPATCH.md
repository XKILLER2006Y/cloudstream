# Task Assignment: explorer_ui_3

## Objective
Conduct a deep, forensic audit of Edge Cases, System WindowInsets / IME handling, System Navigation Modes, Accessibility, and Build / Emulator Tooling in CloudStream v4:
- Keyboard handling: Window insets and IME interactions (`fixIme`, `windowInsets`, `adjustResize`, search input focus/keyboard overlap, bottom sheet keyboard displacement).
- System Navigation: 3-button navigation, gesture navigation, and edge-to-edge display modes across Android versions (Pie / API 28 up to modern API 34+). Visual clipping or overlap with bottom navigation bar, floating action buttons, and scroll views.
- Visuals & Accessibility: OLED dark mode contrast, correct RTL layout mirroring (`layout_marginStart` vs `layout_marginLeft`), zero clipping in scroll views, touch targets meeting minimum 44pt / 48dp HIG/Material standard, motion/animation smoothness.
- Build & Verification Tooling: Verify offline build scripts and test execution commands (`./gradlew.bat :app:compilePrereleaseDebugKotlin --offline`, `./gradlew.bat :app:assemblePrereleaseRelease --offline`, `./gradlew.bat :library:jvmTest :app:testPrereleaseDebugUnitTest --offline`) and inspect BlueStacks 5 emulator ADB setup (`127.0.0.1:5555` / `emulator-5554`, Android 9.0 Pie / API 28, x86_64, 1080x1920).

## References & Inputs
- Authoritative User Request: `c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\ORIGINAL_REQUEST.md`
- Working Directory: `c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\explorer_ui_3`
- Repository Root: `c:\Users\himanshu yadav\Desktop\cloudstream`
- Existing Issues tracker (reference only): `c:\Users\himanshu yadav\Desktop\cloudstream\ISSUES.md`

## Instructions
1. Read `ORIGINAL_REQUEST.md` first.
2. Investigate window insets logic, `UIUtils.kt`, `MainActivity.kt`, `CommonActivity.kt`, manifest windowSoftInputMode configurations, and theme definitions.
3. Check:
   - How `fixIme` / `applyWindowInsets` is implemented across fragments and activities. Are there screens where opening the keyboard obscures inputs or action buttons?
   - How edge-to-edge padding is applied to navigation bars and status bars. Are bottom navigation bars, bottom sheets, or dialog buttons clipped by system gesture bars or 3-button nav?
   - Any LTR hardcoding (`margin_left`, `padding_right`, `gravity="left"`) that breaks RTL mirroring.
   - Any contrast issues in OLED/Amoled themes where text or icons blend into backgrounds.
   - Build script commands and emulator connection status.
4. For each discovered issue, document:
   - Exact file path and line number(s)
   - Component affected
   - Specific defect, root cause, and impact
   - Recommended remediation strategy
5. Write your detailed analysis to `c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\explorer_ui_3\analysis.md` and complete handoff report to `c:\Users\himanshu yadav\Desktop\cloudstream\.agents\teamwork\explorer_ui_3\handoff.md`.
6. Send a message to orchestrator when complete.


## 2026-11-05T19:14:42Z
**Context**: UI/UX Survey Phase
**Content**: 10-minute check-in. What is your current progress on Insets, Navigation Modes, Accessibility & Tooling audit? Please update your progress.md with your latest findings and timestamp.
**Action**: Report current status and estimated time to complete analysis.md and handoff.md.
