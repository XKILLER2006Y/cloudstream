# Project: CloudStream v4 UI/UX Remediation & Hardening

## Architecture
- Target repository: `c:\Users\himanshu yadav\Desktop\cloudstream`
- Architecture boundaries:
  - System Foundation: Window insets, edge-to-edge support, IME interaction, navigation bar modes (`UIHelper.kt`, `MainActivity.kt`).
  - Screen Layouts & Navigation: Primary user flows (Home, Search, Library, Downloads, Details, Settings, Setup, Accounts) across Phone, Tablet, and TV modes (`app/src/main/res/layout/`, `ui/*`).
  - Video Player & Media Overlays: Player view, gesture controls, subtitle rendering/customization, dialogs, orientation and PiP transitions (`ui/player/*`, `ui/subtitles/*`).
  - Visuals, RTL & Accessibility: Touch targets (>=48dp), RTL layout mirroring, TalkBack content descriptions, OLED dark mode contrast (`res/values/styles.xml`, `res/values/colors.xml`, `res/values/dimens.xml`).
  - Verification & Delivery: Offline Gradle builds, JVM unit tests, BlueStacks 5 emulator deployment, live ADB inspection, and `DOCUMENTATION.md`.

## Feature Inventory
| # | Feature / Issue Area | Description | Milestone | Source |
|---|----------------------|-------------|-----------|--------|
| 1 | API 28 Window Insets & Edge-to-Edge Compat | Extend `enableEdgeToEdgeCompat` and `fixSystemBarsPadding` to support Android 9 (API 28) up to API 34+ using WindowInsetsCompat | M1 | Survey (explorer_ui_1, explorer_ui_3) |
| 2 | WindowSoftInputMode & IME Occlusion | Configure `SOFT_INPUT_ADJUST_RESIZE` so keyboard does not overlay inputs, search results, or bottom buttons | M1 | Survey (explorer_ui_3) |
| 3 | Dynamic FAB Navigation Bar Margins | Eliminate Extended FAB overlap with floating dock under 3-button navigation mode | M1 | Survey (explorer_ui_3) |
| 4 | Portrait Fragment Scroll Bottom Padding | Fix `padBottom` suppression across fragments so recyclerviews/scroll views do not clip under the navigation bar | M1 | Survey (explorer_ui_3) |
| 5 | Toolbar Double Top Padding | Resolve double status bar padding in Download Queue and Child Downloads toolbars | M1 | Survey (explorer_ui_1, explorer_ui_3) |
| 6 | Download Queue Button Occlusion | Fix 100% occlusion of `download_queue_button` by bottom navigation bar on phones | M2 | Survey (explorer_ui_1) |
| 7 | Orphaned Library Tab Layout | Clean up unlinked 40dp `library_tab_layout` in `fragment_library.xml` | M2 | Survey (explorer_ui_1, explorer_ui_3) |
| 8 | Episode Item Negative Margin Hacks | Replace `-60dp` and `-50dp` negative margins in `result_episode.xml` and `result_episode_large.xml` with proper constraints | M2 | Survey (explorer_ui_1) |
| 9 | Setup Wizard Button Hierarchy | Invert Setup Wizard button order so Previous precedes Done, and fix D-pad focus flow | M2 | Survey (explorer_ui_1) |
| 10 | D-Pad Focus Navigation Dead Ends | Remove broken references to non-existent `@id/result_bookmark_Button` and fix TV navigation traps in Result, Settings, Home, Library | M2 | Survey (explorer_ui_1) |
| 11 | Player Display Cutout & System Bar Insets | Ensure player controls and seekbars respect display cutouts and navigation bars in fullscreen | M3 | Survey (explorer_ui_2) |
| 12 | Player Gesture Detection & Dead Zone Fix | Fix 200ms-500ms double tap hold dead zone, post-swipe dropped tap, rootWindowInsets NPE risk, and horizontal seek multiplier | M3 | Survey (explorer_ui_2) |
| 13 | Seekbar Scrubbing Auto-Hide Fix | Prevent controls from auto-hiding while user is actively dragging the seekbar | M3 | Survey (explorer_ui_2) |
| 14 | Subtitle Customizer Rendering & Elevation | Fix `OutlineSpan` stroke style, fix elevation live preview, fix `RoundedBackgroundColorSpan` RTL, remove focus-stealing `<requestFocus />` | M3 | Survey (explorer_ui_2) |
| 15 | Subtitle & Speed Dialog Overflows | Fix `subtitle_offset.xml` horizontal overflow in portrait, fix squished speed dialog buttons and formatting | M3 | Survey (explorer_ui_2) |
| 16 | Android TV Player Focus Trap & PiP Fixes | Fix trapped D-pad on `player_pause_play`, fix PiP play button TalkBack label, prevent null aspect ratio crash | M3 | Survey (explorer_ui_2) |
| 17 | Player Sleep Timer | Implement user-facing player sleep timer with duration presets | M3 | Survey (explorer_ui_2, Requirements) |
| 18 | Touch Target Size Remediation (>=48dp) | Expand all interactive elements measuring < 48dp across player, search, result, library, dialogs, and button styles | M4 | Survey (explorer_ui_1, explorer_ui_2, explorer_ui_3) |
| 19 | RTL Layout Mirroring Compliance | Replace hardcoded `ltr`, `left`, `right`, and left/right margins/paddings with start/end attributes | M4 | Survey (explorer_ui_1, explorer_ui_2, explorer_ui_3) |
| 20 | TalkBack Accessibility Descriptions | Correct misassigned and copy-pasted `contentDescription` attributes on search, library, and home views | M4 | Survey (explorer_ui_1) |
| 21 | OLED Dark Mode Contrast Enhancement | Fix `grayTextColor` and icon contrast against `#121214` in `AmoledMode` to meet WCAG AA standard | M4 | Survey (explorer_ui_1, explorer_ui_3) |
| 22 | Offline Build & Test Verification | Validate `:app:compilePrereleaseDebugKotlin`, `:library:jvmTest :app:testPrereleaseDebugUnitTest`, and `:app:assemblePrereleaseRelease` offline | M5 | Requirements |
| 23 | Universal Release APK Generation | Produce signed/unsigned release APK at `C:\Users\himanshu yadav\Desktop\CloudStream-v4-Universal.apk` | M5 | Requirements |
| 24 | BlueStacks 5 Emulator Live Deployment & Verification | Deploy APK via ADB to `127.0.0.1:5555`, verify screens, rotation, keyboard, insets, and player live | M5 | Requirements |
| 25 | Comprehensive DOCUMENTATION.md Production | Document all discovered issues, root causes, remediations, and verification results | M5 | Requirements |

## Milestones
| # | Name | Scope | Dependencies | Status |
|---|------|-------|-------------|--------|
| 1 | Core Insets, Edge-to-Edge & Navigation Foundation | Features 1-5: `UIHelper.kt`, `MainActivity.kt`, fragment bottom padding, toolbar insets | none | DONE |
| 2 | Primary App Screens, Navigation & Layout Flaws | Features 6-10: Downloads, Library, Episode item layouts, Setup wizard, D-pad focus | M1 | DONE |
| 3 | Video Player Controls, Gestures, Overlays & Subtitles | Features 11-17: Player insets, gestures, scrubbing, subtitle styling, dialogs, TV trap, sleep timer | M1 | IN_PROGRESS |
| 4 | Accessibility, Touch Targets, RTL & Visual Polish | Features 18-21: 48dp touch targets, RTL mirroring, TalkBack content descriptions, OLED contrast | M1, M2, M3 | PLANNED |
| 5 | Offline Build, Unit Tests, Emulator Verification & Documentation | Features 22-25: Offline compilation, tests, universal APK, BlueStacks 5 deployment, DOCUMENTATION.md | M1, M2, M3, M4 | PLANNED |

## Interface Contracts
### System Insets & Layout Padding (`UIHelper.kt` ↔ All Fragments & Activities)
- `fixSystemBarsPadding(view: View, padTop: Boolean, padBottom: Boolean, padLeft: Boolean, padRight: Boolean, fixIme: Boolean)`:
  - Must correctly compute status bar, navigation bar, and display cutout insets on API 28 (Android 9) through API 34+.
  - When `padBottom = true`, insets must accommodate both gesture navigation bar (16-24dp) and 3-button navigation bar (48-56dp).
  - When `fixIme = true`, view bottom padding must dynamically expand to accommodate `WindowInsetsCompat.Type.ime()`.
- `MainActivity.kt` ↔ Fragments:
  - Extended FAB margin bottom must dynamically account for the floating navigation dock height + navigation bar inset.
  - Fragments hosting scrollable recyclerviews must add bottom padding or `clipToPadding = false` so last items are fully accessible above the dock.

## Code Layout
- Target repository: `c:\Users\himanshu yadav\Desktop\cloudstream`
- Working branch: `master`
- Core UI Helpers: `app/src/main/java/com/lagradost/cloudstream3/utils/UIHelper.kt`, `CommonActivity.kt`, `MainActivity.kt`
- Screens & UI: `app/src/main/java/com/lagradost/cloudstream3/ui/`
- Player: `app/src/main/java/com/lagradost/cloudstream3/ui/player/`, `app/src/main/java/com/lagradost/cloudstream3/ui/subtitles/`
- Layouts & Resources: `app/src/main/res/layout/`, `app/src/main/res/values/`
- Target APK Delivery: `C:\Users\himanshu yadav\Desktop\CloudStream-v4-Universal.apk`
- Documentation: `c:\Users\himanshu yadav\Desktop\cloudstream\DOCUMENTATION.md`
